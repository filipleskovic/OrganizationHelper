package com.filip.kalendar.sync

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class DriveException(val code: Int, body: String) : IOException("Drive HTTP $code: ${body.take(300)}")

/** Minimalni Drive v3 klijent za jednu JSON datoteku u appDataFolderu. Pozivi su blokirajući. */
class DriveApi(private val token: String) {
    @Serializable private data class FileRef(val id: String)
    @Serializable private data class FileList(val files: List<FileRef> = emptyList())

    /** Obično nula ili jedna; dvije samo ako su se dva uređaja prvi put prijavila istovremeno. */
    fun list(): List<String> {
        val query = URLEncoder.encode("name = '$FILE_NAME'", "UTF-8")
        val body = call("GET", "$API/files?spaces=appDataFolder&orderBy=createdTime&fields=files(id)&q=$query")
        return json.decodeFromString<FileList>(body).files.map { it.id }
    }

    fun read(id: String): String = call("GET", "$API/files/$id?alt=media")

    fun create(content: String) {
        val boundary = "kalendar-7f3a91"
        val body = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n" +
            """{"name":"$FILE_NAME","parents":["appDataFolder"]}""" +
            "\r\n--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n" +
            content + "\r\n--$boundary--"
        call("POST", "$UPLOAD/files?uploadType=multipart", body, "multipart/related; boundary=$boundary")
    }

    fun update(id: String, content: String) {
        call("PATCH", "$UPLOAD/files/$id?uploadType=media", content, "application/json; charset=UTF-8")
    }

    fun delete(id: String) {
        call("DELETE", "$API/files/$id")
    }

    private fun call(method: String, url: String, body: String? = null, contentType: String? = null): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            // HttpURLConnection službeno ne poznaje PATCH; Google ga prihvaća kao POST s ovim zaglavljem
            connection.requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") connection.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                val bytes = body.toByteArray()
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", contentType)
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                throw DriveException(code, connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty())
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val API = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3"
        private const val FILE_NAME = "kalendar.json"

        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
