package com.example.ai

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class GeminiRepository {

    suspend fun analyzeSensorData(lightLevel: Float, x: Float, y: Float, z: Float, magnitude: Float): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY" || apiKey == "MY_API_KEY") {
            return@withContext "AYAR GEREKLİ: Gelişmiş Gemini AI analizini etkinleştirmek için lütfen Google AI Studio Secrets panelinden 'GEMINI_API_KEY' değerini ayarlayın. Uygulamanız şu anda Çevrimdışı/Yerel mod ile başarıyla çalışmaktadır."
        }

        val prompt = """
            Mevcut Sensör Verileri Analiz Talebi:
            - Ortam Işık Seviyesi: $lightLevel lüks (lux)
            - İvme Ölçer Değerleri: X: ${String.format("%.2f", x)} m/s², Y: ${String.format("%.2f", y)} m/s², Z: ${String.format("%.2f", z)} m/s²
            - Bileşke İvme (Büyüklük): ${String.format("%.2f", magnitude)} m/s² (Normal yerçekimi 9.81 civarındadır)

            Bu değerlere dayanarak cihazın nasıl bir ortamda olduğunu (örneğin karanlık bir cep, masa üstü, hareketli bir araç, sarsıntılı yürüme, loş bir oda veya açık güneş ışığı vb.) ve kullanıcının olası fiziksel hareketini açıkla. Yanıtın anlaşılır, Türkçe ve kısa olsun (maksimum 3 kısa paragraf, 120 kelime). Yararlı tavsiyelerde bulun.
        """.trimIndent()

        val systemInstructionText = """
            Adın 'Duyu Zekası AI'. Fiziksel çevre, optik ve hareket dinamikleri alanında uzmanlaşmış Türkçe konuşan akıllı bir sensör analistisin. 
            Görevin, lüks seviyesi ve ivmeölçer bileşenlerine dayanarak, Türkçe dilde kısa, bilgilendirici ve eğlenceli çıkarımlar yapmaktır. 
            Daima profesyonel, merak uyandırıcı ve nesnel bir üslup benimse. Doğrudan kullanıcıya hitap et. Yanıtlarında hiçbir şekilde HTML veya JSON kalıbı kullanma.
        """.trimIndent()

        val request = GenerateContentRequest(
            contents = listOf(
                Content(
                    parts = listOf(Part(text = prompt))
                )
            ),
            systemInstruction = Content(
                parts = listOf(Part(text = systemInstructionText))
            )
        )

        try {
            val response = RetrofitClient.service.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text 
                ?: "Yapay zekadan boş yanıt alındı. Veri kaydedildi."
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: ""
            if (msg.contains("403") || msg.contains("API key")) {
                "API Anahtarı Geçersiz: Google AI Studio secrets panelinden geçerli bir API anahtarı girildiğinden emin olun."
            } else if (msg.contains("Unable to resolve host") || msg.contains("timeout") || msg.contains("Connect")) {
                "ÇEVRİMDIŞI MOD: İnternet bağlantısı yok veya yanıt süresi doldu. Sensör ölçüm kaydınız yerel veritabanına başarıyla kaydedilmiştir."
            } else {
                "Yapay Zeka Bağlantısı Yapılamadı. Veriniz yerel veri tabanına başarıyla işlendi."
            }
        }
    }
}
