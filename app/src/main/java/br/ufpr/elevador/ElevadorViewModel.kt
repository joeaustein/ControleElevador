package br.ufpr.elevador

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ElevadorViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("elevador_prefs", Context.MODE_PRIVATE)
    private val keyEndereco = "endereco_esp32"
    private val defaultEndereco = "10.0.2.2:8180"

    private val _uiState = MutableStateFlow(
        UiState(
            endereco = prefs.getString(keyEndereco, defaultEndereco) ?: defaultEndereco,
            conexao = Conexao.CONECTANDO,
            estado = null,
            ultimoEstado = null,
            resultadoChamada = null,
            enviandoChamada = false
        )
    )
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var falhasConsecutivas = 0
    private var pollingJob: Job? = null

    fun atualizarEnderecoTexto(novoTexto: String) {
        _uiState.update { it.copy(endereco = novoTexto) }
    }

    fun conectar(novoEndereco: String = _uiState.value.endereco) {
        val enderecoFormatado = novoEndereco.trim()
        val enderecoFinal = if (enderecoFormatado.isEmpty()) defaultEndereco else enderecoFormatado

        prefs.edit { putString(keyEndereco, enderecoFinal) }

        _uiState.update {
            it.copy(
                endereco = enderecoFinal,
                conexao = Conexao.CONECTANDO,
                estado = null
            )
        }
        iniciarPolling()
    }

    fun iniciarPolling() {
        pararPolling()
        falhasConsecutivas = 0
        _uiState.update { it.copy(conexao = Conexao.CONECTANDO) }

        pollingJob = viewModelScope.launch {
            while (isActive) {
                val enderecoAtual = _uiState.value.endereco
                try {
                    val novoEstado = ElevadorApi.estado(enderecoAtual)
                    falhasConsecutivas = 0
                    _uiState.update { current ->
                        current.copy(
                            conexao = Conexao.CONECTADO,
                            estado = novoEstado,
                            ultimoEstado = novoEstado
                        )
                    }
                } catch (e: Exception) {
                    falhasConsecutivas++
                    if (falhasConsecutivas >= 2) {
                        _uiState.update { current ->
                            current.copy(
                                conexao = Conexao.PERDIDA,
                                estado = null
                            )
                        }
                    }
                }
                delay(1000)
            }
        }
    }

    fun pararPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    fun chamarAndar(andar: Int) {
        val currentState = _uiState.value
        if (currentState.enviandoChamada || currentState.conexao != Conexao.CONECTADO) {
            return
        }

        _uiState.update { it.copy(enviandoChamada = true) }

        viewModelScope.launch {
            val enderecoAtual = _uiState.value.endereco
            try {
                val resposta = ElevadorApi.chamar(enderecoAtual, andar)
                falhasConsecutivas = 0
                val resUi = criarResultadoUi(resposta.resultado, andar)

                _uiState.update { current ->
                    current.copy(
                        conexao = Conexao.CONECTADO,
                        estado = resposta.estadoElevador,
                        ultimoEstado = resposta.estadoElevador,
                        resultadoChamada = resUi,
                        enviandoChamada = false
                    )
                }
            } catch (e: Exception) {
                falhasConsecutivas++
                val resUi = ResultadoUi(
                    mensagem = "Falha ao enviar chamada: sem conexão. Nada foi enviado/confirmado.",
                    tipo = TipoResultado.RECUSA
                )
                val novaConexao = if (falhasConsecutivas >= 2) Conexao.PERDIDA else _uiState.value.conexao
                val novoEstado = if (novaConexao == Conexao.PERDIDA) null else _uiState.value.estado

                _uiState.update { current ->
                    current.copy(
                        conexao = novaConexao,
                        estado = novoEstado,
                        resultadoChamada = resUi,
                        enviandoChamada = false
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        pararPolling()
    }
}
