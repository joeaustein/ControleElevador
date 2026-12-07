package br.ufpr.elevador

enum class Conexao {
    CONECTANDO,
    CONECTADO,
    PERDIDA
}

enum class TipoResultado {
    SUCESSO,
    INFORMATIVA,
    RECUSA
}

data class EstadoElevador(
    val estado: String,   // "SEM_REFERENCIA", "PARADO", "MOVENDO"
    val andar: Int,        // 1 ou 2 quando PARADO; 0 nos demais casos
    val destino: Int       // 1 ou 2 quando MOVENDO; 0 nos demais casos
)

data class RespostaChamada(
    val resultado: String, // "ACEITA", "MESMO_ANDAR", "OCUPADO", "INDISPONIVEL", "INVALIDA"
    val estadoElevador: EstadoElevador
)

data class ResultadoUi(
    val mensagem: String,
    val tipo: TipoResultado,
    val timestampMs: Long = System.currentTimeMillis()
)

data class UiState(
    val endereco: String = "10.0.2.2:8180",
    val conexao: Conexao = Conexao.CONECTANDO,
    val estado: EstadoElevador? = null,
    val ultimoEstado: EstadoElevador? = null,
    val resultadoChamada: ResultadoUi? = null,
    val enviandoChamada: Boolean = false
)

fun criarResultadoUi(resultado: String, andarSolicitado: Int): ResultadoUi {
    return when (resultado) {
        "ACEITA" -> ResultadoUi(
            mensagem = "Chamada aceita: indo para o andar $andarSolicitado",
            tipo = TipoResultado.SUCESSO
        )
        "MESMO_ANDAR" -> ResultadoUi(
            mensagem = "O elevador já está no andar $andarSolicitado",
            tipo = TipoResultado.INFORMATIVA
        )
        "OCUPADO" -> ResultadoUi(
            mensagem = "Chamada recusada: elevador em movimento",
            tipo = TipoResultado.RECUSA
        )
        "INDISPONIVEL" -> ResultadoUi(
            mensagem = "Chamada recusada: elevador sem posição de referência",
            tipo = TipoResultado.RECUSA
        )
        "INVALIDA" -> ResultadoUi(
            mensagem = "Chamada recusada: andar inválido",
            tipo = TipoResultado.RECUSA
        )
        else -> ResultadoUi(
            mensagem = "Chamada recusada: resposta desconhecida ($resultado)",
            tipo = TipoResultado.RECUSA
        )
    }
}
