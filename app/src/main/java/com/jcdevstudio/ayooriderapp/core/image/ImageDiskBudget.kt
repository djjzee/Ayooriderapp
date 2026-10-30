package com.jcdevstudio.ayooriderapp.core.image

import java.io.File

/** Removes least recently displayed entries, including their validator metadata. */
internal object ImageDiskBudget {
    fun trim(folder:File,maxBytes:Long) {
        val all=folder.listFiles()?.filter { it.isFile }.orEmpty()
        var size=all.sumOf { it.length() }
        for(image in all.filter { it.extension=="webp" }.sortedBy { it.lastModified() }) {
            if(size<=maxBytes)break
            val meta=File(folder,image.nameWithoutExtension+".json")
            val removed=image.length()+meta.length()
            if(image.delete()){meta.delete();size-=removed}
        }
    }
}
