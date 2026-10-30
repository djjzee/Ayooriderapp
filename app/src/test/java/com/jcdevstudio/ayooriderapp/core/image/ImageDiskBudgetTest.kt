package com.jcdevstudio.ayooriderapp.core.image

import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File

class ImageDiskBudgetTest {
    @get:Rule val temp=TemporaryFolder()
    private fun entry(name:String,age:Long):File = File(temp.root,"$name.webp").apply { writeBytes(ByteArray(100));setLastModified(age);File(temp.root,"$name.json").writeText("{}") }
    @Test fun evictsOldestImageAndMetadataTogether() {
        val old=entry("old",1000);val newest=entry("new",2000)
        ImageDiskBudget.trim(temp.root,110)
        assertFalse(old.exists());assertFalse(File(temp.root,"old.json").exists());assertTrue(newest.exists())
        assertTrue(temp.root.listFiles()!!.sumOf { it.length() }<=110)
    }
    @Test fun recentlyViewedImageSurvivesEviction() {
        val viewed=entry("viewed",1000);val other=entry("other",2000);viewed.setLastModified(3000)
        ImageDiskBudget.trim(temp.root,110)
        assertTrue(viewed.exists());assertFalse(other.exists())
    }
    @Test fun smallCacheDoesNotDeleteImages() {
        val image=entry("keep",1000);ImageDiskBudget.trim(temp.root,1000);assertTrue(image.exists())
    }
}
