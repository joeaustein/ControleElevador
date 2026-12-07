package br.ufpr.elevador

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object ElevadorApi {

    private fun normalizarBase(base: String): String {
        var s = base.trim()
        while (s.endsWith("/")) {
            s = s.substring(0, s.length - 1)
        }
        if (!s.startsWith("http://") && !s.startsWith("https://")) {
            s = "http://$s"
        }
        return s
    }

    private fun parseEstado(json: JSONObject): EstadoElevador {
        if (!json.has("estado") || !json.has("andar") || !json.has("destino")) {
            throw IllegalArgumentException("Campos obrigatórios ausentes no estado")
        }
        val estado = json.getString("estado")
        val andar = json.getInt("andar")
        val destino = json.getInt("destino")

        if (estado !in listOf("SEM_REFERENCIA", "PARADO", "MOVENDO")) {
            throw IllegalArgumentException("Valor de estado inválido: $estado")
        }

        if (estado == "PARADO" && andar !in 1..2) {
            throw IllegalArgumentException("Andar inválido para PARADO: $andar")
        }

        if (estado == "MOVENDO" && destino !in 1..2) {
            throw IllegalArgumentException("Destino inválido para MOVENDO: $destino")
        }

        return EstadoElevador(estado = estado, andar = andar, destino = destino)
    }

    suspend fun estado(base: String): EstadoElevador = withContext(Dispatchers.IO) {
        val urlBase = normalizarBase(base)
        val url = URL("$urlBase/estado")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 1500
            connection.readTimeout = 1500
            connection.doInput = true

            val code = connection.responseCode
            if (code != 200) {
                throw IOException("HTTP error: $code")
            }

            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(text)
            parseEstado(json)
        } finally {
            connection.disconnect()
        }
    }

    suspend fun chamar(base: String, andar: Int): RespostaChamada = withContext(Dispatchers.IO) {
        val urlBase = normalizarBase(base)
        val url = URL("$urlBase/chamar?andar=$andar")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 2000
            connection.readTimeout = 2000
            connection.doInput = true
            connection.doOutput = false

            val code = connection.responseCode
            if (code != 200 && code != 400) {
                throw IOException("HTTP error: $code")
            }

            val stream = if (code == 200) connection.inputStream else connection.errorStream
                ?: throw IOException("Stream de resposta nulo (HTTP $code)")

            val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(text)

            if (!json.has("resultado")) {
                throw IllegalArgumentException("Campo 'resultado' ausente")
            }

            val resultado = json.getString("resultado")
            val validos = listOf("ACEITA", "MESMO_ANDAR", "OCUPADO", "INDISPONIVEL", "INVALIDA")
            if (resultado !in validos) {
                throw IllegalArgumentException("Resultado desconhecido: $resultado")
            }

            val estadoElevador = parseEstado(json)
            RespostaChamada(resultado = resultado, estadoElevador = estadoElevador)
        } finally {
            connection.disconnect()
        }
    }
}
