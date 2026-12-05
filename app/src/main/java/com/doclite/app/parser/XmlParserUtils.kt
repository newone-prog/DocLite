package com.doclite.app.parser

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

object XmlParserUtils {
    fun createPullParser(): XmlPullParser {
        return try {
            Xml.newPullParser()
        } catch (_: Throwable) {
            XmlPullParserFactory.newInstance().apply {
                isNamespaceAware = false
            }.newPullParser()
        }
    }
}

