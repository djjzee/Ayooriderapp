package com.jcdevstudio.ayooriderapp.core.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.LruCache
import com.jcdevstudio.ayooriderapp.core.config.AppEnvironment
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Shared by ordinary remote images, profile photos and store logos. No UI-thread disk reads. */
internal object PhoneImageCache {
    private const val DISK_BYTES = 48L * 1024 * 1024
    private const val FRESH_MS = 7L * 24 * 60 * 60 * 1000
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val workSlots=Semaphore(2)
    private val locks = Array(32) { Mutex() }
    private val diskLock = Any()
    private val memory = object : LruCache<String, Bitmap>(minOf(16*1024, (Runtime.getRuntime().maxMemory()/1024/12).toInt())) {
        override fun sizeOf(key: String, value: Bitmap) = (value.allocationByteCount/1024).coerceAtLeast(1)
    }
    fun resolve(raw: String): String = if(raw.startsWith("http://") || raw.startsWith("https://")) raw
        else AppEnvironment.apiBaseUrl.substringBefore("/api/").trimEnd('/') + "/" + raw.trimStart('/')
    private fun id(url: String) = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun key(url: String, side: Int) = "$url#${side.coerceIn(64,1080)}"
    fun peek(raw: String?, maxSide: Int = 1080): Bitmap? = raw?.takeIf { it.isNotBlank() }?.let { memory.get(key(resolve(it.trim()),maxSide)) }
    // v3 refreshes older cached WebP/JPEG copies after AVIF delivery was enabled.
    private fun dir(c: Context) = File(c.cacheDir,"ayoo_images_v3").apply { mkdirs() }
    private fun lock(url: String) = locks[(url.hashCode() and Int.MAX_VALUE)%locks.size]

    private fun decode(bytes: ByteArray, side: Int): Bitmap? {
        val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
        if(bounds.outWidth<=0 || bounds.outHeight<=0) return null
        var sample=1
        while(maxOf(bounds.outWidth,bounds.outHeight)/sample>side*2)sample*=2
        val original=BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply { inSampleSize=sample }) ?: return null
        val longest=maxOf(original.width,original.height)
        if(longest<=side)return original
        val scaled=Bitmap.createScaledBitmap(original,(original.width.toLong()*side/longest).toInt().coerceAtLeast(1),(original.height.toLong()*side/longest).toInt().coerceAtLeast(1),true)
        if(scaled!==original)original.recycle()
        return scaled
    }
    private fun thumbnail(bitmap:Bitmap,side:Int):Bitmap {
        val longest=maxOf(bitmap.width,bitmap.height)
        if(longest<=side)return bitmap
        return Bitmap.createScaledBitmap(bitmap,(bitmap.width.toLong()*side/longest).toInt().coerceAtLeast(1),(bitmap.height.toLong()*side/longest).toInt().coerceAtLeast(1),true)
    }
    @Suppress("DEPRECATION")
    private fun encoded(bitmap: Bitmap): ByteArray = ByteArrayOutputStream().use { out ->
        check(bitmap.compress(if(Build.VERSION.SDK_INT>=30)Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP,82,out))
        out.toByteArray()
    }
    private fun put(file: File, bytes: ByteArray) {
        val temp=File(file.parentFile,file.name+".tmp")
        try { temp.writeBytes(bytes);check(temp.renameTo(file)) } finally { temp.delete() }
    }
    private fun trim(folder: File) = synchronized(diskLock) {
        ImageDiskBudget.trim(folder,DISK_BYTES)
    }

    private fun save(c:Context,url:String,bitmap:Bitmap,metadata:JSONObject) {
        synchronized(diskLock) {
            val folder=dir(c);val hash=id(url)
            put(File(folder,"$hash.webp"),encoded(bitmap))
            put(File(folder,"$hash.json"),metadata.toString().toByteArray())
            trim(folder)
        }
    }
    private fun legacy(c:Context,url:String):File? {
        val hash=id(url)
        return listOf("ayoo_image_cache","ayoo_rider_image_cache").map { File(c.filesDir,"$it/$hash.img") }.firstOrNull { it.isFile && it.length() in 1..(12L*1024*1024) }
    }
    suspend fun load(context:Context,raw:String?,maxSide:Int=1080):Bitmap? = withContext(Dispatchers.IO) {
        if(raw.isNullOrBlank())return@withContext null
        val c=context.applicationContext;val url=resolve(raw.trim());val side=maxSide.coerceIn(64,1080)
        try { workSlots.withPermit { lock(url).withLock {
            val folder=dir(c);val file=File(folder,id(url)+".webp");val meta=File(folder,id(url)+".json")
            var bitmap=peek(url,side)
            if(bitmap==null && file.isFile)bitmap=runCatching { if(file.length()>4*1024*1024)null else decode(file.readBytes(),side) }.getOrNull()
            if(bitmap==null && !file.exists()) {
                legacy(c,url)?.let { old ->
                    bitmap=runCatching { decode(old.readBytes(),1080)?.also { save(c,url,it,JSONObject()) } }.getOrNull()
                    if(bitmap!=null)old.delete()
                }
            }
            if(bitmap!=null) {
                bitmap=thumbnail(bitmap!!,side)
                memory.put(key(url,side),bitmap!!)
                file.setLastModified(System.currentTimeMillis())
                // Paint stale images immediately, then check for a replacement without blanking the UI.
                if(!meta.exists() || System.currentTimeMillis()-meta.lastModified()>FRESH_MS)scope.launch { workSlots.withPermit { lock(url).withLock { refresh(c,url,side,false) } } }
                return@withLock bitmap
            }
            // Corrupt entries are replaced through the same bounded download path.
            runCatching { file.delete();meta.delete() }
            refresh(c,url,side,true)
        } } } catch(error:OutOfMemoryError) { memory.evictAll();null }
    }
    private fun refresh(c:Context,url:String,side:Int,force:Boolean):Bitmap? {
        val folder=dir(c);val meta=File(folder,id(url)+".json");val image=File(folder,id(url)+".webp")
        if(!force && meta.isFile && System.currentTimeMillis()-meta.lastModified()<FRESH_MS)return peek(url,side)
        val headers=runCatching { JSONObject(meta.readText()) }.getOrDefault(JSONObject())
        val connection=runCatching { URL(url).openConnection() as HttpURLConnection }.getOrNull() ?: return null
        return try {
            connection.connectTimeout=10000;connection.readTimeout=15000
            connection.setRequestProperty("Accept",if(Build.VERSION.SDK_INT>=31)"image/avif,image/webp,image/*" else "image/webp,image/*")
            headers.optString("etag").takeIf { it.isNotBlank() }?.let { connection.setRequestProperty("If-None-Match",it) }
            headers.optString("modified").takeIf { it.isNotBlank() }?.let { connection.setRequestProperty("If-Modified-Since",it) }
            if(connection.responseCode==304 && image.isFile){meta.setLastModified(System.currentTimeMillis());return peek(url,side)}
            if(connection.responseCode !in 200..299){if(meta.isFile)meta.setLastModified(System.currentTimeMillis()-FRESH_MS+15*60*1000);return null}
            val bytes=connection.inputStream.use { input ->
                val out=ByteArrayOutputStream();val buffer=ByteArray(8192)
                while(true){val count=input.read(buffer);if(count<0)break;check(out.size()+count<=12*1024*1024);out.write(buffer,0,count)}
                out.toByteArray()
            }
            val full=decode(bytes,1080) ?: return null
            val noStore=connection.getHeaderField("Cache-Control").orEmpty().contains("no-store",true)
            val shown=thumbnail(full,side)
            if(!noStore) {
                val next=JSONObject().put("etag",connection.getHeaderField("ETag") ?: "").put("modified",connection.getHeaderField("Last-Modified") ?: "")
                runCatching { save(c,url,full,next) }
                // Remove all decoded sizes of this URL when its stored content changes.
                memory.snapshot().keys.filter { it.startsWith("$url#") }.forEach { memory.remove(it) }
                memory.put(key(url,side),shown)
            } else {
                image.delete();meta.delete()
                memory.snapshot().keys.filter { it.startsWith("$url#") }.forEach { memory.remove(it) }
            }
            if(shown!==full)full.recycle()
            shown
        } catch(_:OutOfMemoryError) { memory.evictAll();null
        } catch(_:Exception) {
            // Offline cache remains visible; wait at least 15 minutes before trying a stale refresh again.
            if(meta.isFile)meta.setLastModified(System.currentTimeMillis()-FRESH_MS+15*60*1000)
            null
        } finally { connection.disconnect() }
    }
}
