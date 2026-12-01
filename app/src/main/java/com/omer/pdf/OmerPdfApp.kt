package com.omer.pdf

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class OmerPdfApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
    }
}
