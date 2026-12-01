package com.example

import com.example.ai.ChatbotEngine
import com.example.data.PreloadedData
import com.example.model.BackupData
import com.example.model.Product
import com.example.model.ProductSize
import com.example.model.PronunciationCorrection
import com.example.speech.TtsManager
import com.example.speech.VoicePresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun `chatbot answers specific size price correctly`() {
        val engine = ChatbotEngine()
        val products = PreloadedData.initialProducts
        val knowledge = PreloadedData.initialKnowledge

        val reply = engine.processQuery("ভার্টিমেক ৫০ মিলি এর দাম কত?", products, knowledge)
        assertNotNull(reply.matchedProduct)
        assertEquals("৫০ মিলি", reply.matchedSize?.sizeLabel)
        assertTrue(reply.replyText.contains("১৯০ টাকা"))
    }

    @Test
    fun `chatbot distinguishes 250ml from 50ml without partial digit collision`() {
        val engine = ChatbotEngine()
        val products = PreloadedData.initialProducts
        val knowledge = PreloadedData.initialKnowledge

        val reply = engine.processQuery("এমিস্টার টপ ২৫০ মিলি এর দাম কত?", products, knowledge)
        assertNotNull(reply.matchedProduct)
        assertEquals("২৫০ মিলি", reply.matchedSize?.sizeLabel)
        assertTrue(reply.replyText.contains("১০৫০ টাকা"))
    }

    @Test
    fun `chatbot parses english digits and ml units for product sizes`() {
        val engine = ChatbotEngine()
        val products = PreloadedData.initialProducts
        val knowledge = PreloadedData.initialKnowledge

        val reply = engine.processQuery("ভার্টিমেক 50 ml দাম কত?", products, knowledge)
        assertNotNull(reply.matchedProduct)
        assertEquals("৫০ মিলি", reply.matchedSize?.sizeLabel)
    }

    @Test
    fun `chatbot corrects misheard product name vitavax`() {
        val engine = ChatbotEngine()
        val products = PreloadedData.initialProducts
        val knowledge = PreloadedData.initialKnowledge

        val reply = engine.processQuery("ভিটাবাক্স এর দাম কত?", products, knowledge)
        assertNotNull(reply.matchedProduct)
        assertTrue(reply.replyText.contains("ভিটাভ্যাক্স"))
    }

    @Test
    fun `chatbot uses custom pronunciation dictionary and productId`() {
        val engine = ChatbotEngine()
        val products = PreloadedData.initialProducts
        val knowledge = PreloadedData.initialKnowledge

        val customDictionary = listOf(
            PronunciationCorrection(
                misheardWord = "আমিস্টর টপ",
                correctProductName = "পুরাতন নাম",
                productId = 1L
            )
        )

        val reply = engine.processQuery("আমিস্টর টপ এর দাম কত?", products, knowledge, customDictionary)
        assertNotNull(reply.matchedProduct)
        assertEquals("এমিস্টার টপ ৩২৫ এসসি", reply.matchedProduct?.name)
    }

    @Test
    fun `voice presets contains diverse personas`() {
        val presets = VoicePresets.presets
        assertTrue(presets.isNotEmpty())
        assertTrue(presets.any { it.genderLabel == "মহিলা কণ্ঠ" })
        assertTrue(presets.any { it.genderLabel == "পুরুষ কণ্ঠ" })
    }

    @Test
    fun `tts sanitizer converts units without corrupting english chemical names`() {
        val input = "Lambda-Cyhalothrin 2.5% EC প্রতি লিটার 1 L ও 50ml দাম ৳240"
        val clean = TtsManager.sanitizeBengaliSpeechText(input)
        assertTrue(clean.contains("Lambda-Cyhalothrin"))
        assertFalse(clean.contains("লিটার, ambda"))
        assertTrue(clean.contains("ইসি"))
        assertTrue(clean.contains("মিলি"))
        assertTrue(clean.contains("লিটার"))
        assertTrue(clean.contains("টাকা"))
    }

    @Test
    fun `backup data defaults to schema version 2`() {
        val backup = BackupData()
        assertEquals(2, backup.version)
    }

    @Test
    fun `chatbot recognizes comma separated keywords from product add`() {
        val engine = ChatbotEngine()
        val karateProduct = Product(
            id = 10,
            name = "করাটে ২.৫ ইসি",
            genericName = "Lambda-Cyhalothrin 2.5% EC",
            category = "কীটনাশক",
            sizes = listOf(ProductSize("৫০ মিলি", 160.0, 10))
        )
        val products = PreloadedData.initialProducts + karateProduct
        val knowledge = PreloadedData.initialKnowledge

        val keywordsInput = "কোরাটে, কারাটে, ক্যারাটে, কোরাতি"
        val parsedKeywords = keywordsInput.split(',', '，', '\n').map { it.trim() }.filter { it.isNotBlank() }
        assertEquals(4, parsedKeywords.size)

        val customDict = parsedKeywords.map {
            PronunciationCorrection(
                misheardWord = it,
                correctProductName = "করাটে ২.৫ ইসি",
                productId = 10
            )
        }

        val reply = engine.processQuery("কোরাটে এর দাম কত?", products, knowledge, customDict)
        assertEquals("করাটে ২.৫ ইসি", reply.matchedProduct?.name)
    }

    @Test
    fun `ocr matcher identifies amistar top and pack size from english bottle label`() {
        val matcher = com.example.ai.OcrProductMatcher()
        val products = PreloadedData.initialProducts

        val match = matcher.matchProduct(
            ocrText = "Syngenta AMISTAR TOP 325 SC Azoxystrobin Fungicide Net Vol 100 ml",
            products = products
        )
        assertNotNull(match)
        assertEquals("এমিস্টার টপ ৩২৫ এসসি", match?.product?.name)
        assertEquals("১০০ মিলি", match?.matchedSize?.sizeLabel)
    }

    @Test
    fun `ocr matcher identifies vertimec and ridomil gold from bottle text`() {
        val matcher = com.example.ai.OcrProductMatcher()
        val products = PreloadedData.initialProducts

        val vertimec = matcher.matchProduct("VERTIMEC 018 EC Abamectin 50ml", products)
        assertEquals("ভার্টিমেক ০১৮ ইসি", vertimec?.product?.name)
        assertEquals("৫০ মিলি", vertimec?.matchedSize?.sizeLabel)

        val ridomil = matcher.matchProduct("Ridomil Gold 68 WG Mancozeb 250 g", products)
        assertEquals("রিডোমিল গোল্ড ৬৮ ডব্লিউজি", ridomil?.product?.name)
        assertEquals("২৫০ গ্রাম", ridomil?.matchedSize?.sizeLabel)
    }

    @Test
    fun `ocr matcher transliterates bengali product name for custom product without english generic`() {
        val matcher = com.example.ai.OcrProductMatcher()
        val karate = Product(
            id = 20L,
            name = "করাটে ২.৫ ইসি",
            genericName = "",
            category = "কীটনাশক",
            sizes = listOf(ProductSize("৫০ মিলি", 160.0, 10))
        )

        val match = matcher.matchProduct("KARATE 2.5 EC 50 ml", listOf(karate))
        assertNotNull(match)
        assertEquals("করাটে ২.৫ ইসি", match?.product?.name)
        assertEquals("৫০ মিলি", match?.matchedSize?.sizeLabel)
    }

    @Test
    fun `ocr matcher ignores generic warning labels without product match`() {
        val matcher = com.example.ai.OcrProductMatcher()
        val products = PreloadedData.initialProducts

        val match = matcher.matchProduct(
            "WARNING KEEP OUT OF REACH OF CHILDREN SHAKE WELL BEFORE USE",
            products
        )
        assertEquals(null, match)
    }

    @Test
    fun `chatbot flags unknown query as unanswered and answers once trained`() {
        val engine = ChatbotEngine()
        val products = PreloadedData.initialProducts
        val knowledge = PreloadedData.initialKnowledge

        val unknownQuestion = "ভুট্টার ফল আর্মিওয়ার্ম পোকা দমনে কী দিব?"
        val initialReply = engine.processQuery(unknownQuestion, products, knowledge)
        assertTrue(initialReply.isUnanswered)

        val trainedEntry = com.example.model.KnowledgeEntry(
            id = 99L,
            topic = "ভুট্টার ফল আর্মিওয়ার্ম",
            question = unknownQuestion,
            answer = "ভুট্টার ফল আর্মিওয়ার্ম দমনে ইসি গ্রুপের প্রো-ক্লেইম বা নাইট্রো স্প্রে করুন।",
            keywords = listOf("ভুট্টা", "আর্মিওয়ার্ম")
        )
        val afterTrainReply = engine.processQuery(unknownQuestion, products, knowledge + trainedEntry)
        assertFalse(afterTrainReply.isUnanswered)
        assertTrue(afterTrainReply.replyText.contains("ইসি গ্রুপের প্রো-ক্লেইম"))
    }

    @Test
    fun `quick price helpers parse bengali and english digits cleanly`() {
        assertEquals(320.0, com.example.ui.components.parseFlexiblePrice("৩২০"))
        assertEquals(280.5, com.example.ui.components.parseFlexiblePrice("২৮০.৫"))
        assertEquals(195.0, com.example.ui.components.parseFlexiblePrice("195"))
        assertEquals(null, com.example.ui.components.parseFlexiblePrice("."))
        assertEquals("280", com.example.ui.components.formatPriceForInput(280.0))
        assertEquals("280.5", com.example.ui.components.formatPriceForInput(280.5))
    }

    @Test
    fun `product name validator blocks duplicates ignoring whitespace and english case`() {
        val existing = listOf(
            Product(id = 1L, name = "ক্যাকটাস"),
            Product(id = 2L, name = "Amistar Top 325 SC")
        )

        // Exact & whitespace-padded Bengali duplicate
        assertTrue(com.example.model.ProductNameValidator.isDuplicateProductName("ক্যাকটাস", existing))
        assertTrue(com.example.model.ProductNameValidator.isDuplicateProductName("  ক্যাকটাস   ", existing))

        // Case-insensitive & multi-space English duplicate
        assertTrue(com.example.model.ProductNameValidator.isDuplicateProductName("amistar   top 325 sc", existing))

        // Unique product name is allowed
        assertFalse(com.example.model.ProductNameValidator.isDuplicateProductName("ভার্টিমেক", existing))

        // Editing the same product keeps its own name valid, while renaming to another existing name is blocked
        assertFalse(
            com.example.model.ProductNameValidator.isDuplicateProductName(
                candidateName = " ক্যাকটাস ",
                existingProducts = existing,
                excludingProductId = 1L
            )
        )
        assertTrue(
            com.example.model.ProductNameValidator.isDuplicateProductName(
                candidateName = "amistar top 325 sc",
                existingProducts = existing,
                excludingProductId = 1L
            )
        )
    }
}
