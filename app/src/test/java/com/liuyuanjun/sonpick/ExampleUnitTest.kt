package com.liuyuanjun.sonpick

import com.liuyuanjun.sonpick.lyric.LrcParser
import com.liuyuanjun.sonpick.webdav.WebDavEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun `test lrc parser with bilingual lyrics and seeking`() {
    val sampleLrc = """
      [ti:青花瓷]
      [ar:周杰伦]
      [00:00.00]素胚勾勒出青花笔锋浓转淡
      [00:00.10]Outlining the blue and white porcelain
      [00:05.40]瓶身描绘的牡丹一如你初妆
      [00:05.50]Peonies drawn on the vase resemble your makeup
      [00:11.80]冉冉檀香透过窗心事我了然
    """.trimIndent()

    val parsed = LrcParser.parse(sampleLrc)
    assertEquals(3, parsed.size)
    assertEquals("素胚勾勒出青花笔锋浓转淡", parsed[0].text)
    assertEquals("Outlining the blue and white porcelain", parsed[0].translation)

    // Test active index search
    val indexAt3s = LrcParser.findActiveIndex(parsed, 3.0f)
    assertEquals(0, indexAt3s)

    val indexAt7s = LrcParser.findActiveIndex(parsed, 7.0f)
    assertEquals(1, indexAt7s)

    val indexAt15s = LrcParser.findActiveIndex(parsed, 15.0f)
    assertEquals(2, indexAt15s)
  }

  @Test
  fun `test webdav xml parsing`() {
    val xml = """
      <?xml version="1.0" encoding="utf-8" ?>
      <d:multistatus xmlns:d="DAV:">
        <d:response>
          <d:href>/music/flac/Track01.flac</d:href>
          <d:propstat>
            <d:prop>
              <d:displayname>Track01.flac</d:displayname>
              <d:getcontentlength>34567890</d:getcontentlength>
              <d:getcontenttype>audio/flac</d:getcontenttype>
            </d:prop>
            <d:status>HTTP/1.1 200 OK</d:status>
          </d:propstat>
        </d:response>
      </d:multistatus>
    """.trimIndent()

    val resources = WebDavEngine.parsePropfindXml(xml, "https://nas.local:5006")
    assertEquals(1, resources.size)
    assertEquals("Track01.flac", resources[0].name)
    assertTrue(resources[0].isAudio)
  }
}
