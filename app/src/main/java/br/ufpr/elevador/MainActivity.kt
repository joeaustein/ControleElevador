package br.ufpr.elevador

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: ElevadorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                ElevadorApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElevadorApp(viewModel: ElevadorViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                viewModel.iniciarPolling()
            } else if (event == Lifecycle.Event.ON_STOP) {
                viewModel.pararPolling()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Elevador", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Endereço
            EnderecoSection(
                endereco = uiState.endereco,
                onEnderecoChange = { viewModel.atualizarEnderecoTexto(it) },
                onConectar = { viewModel.conectar() }
            )

            // 2. Status de Conexão
            IndicadorConexao(conexao = uiState.conexao)

            // 3. Cartão de Estado
            CartaoEstado(
                conexao = uiState.conexao,
                estado = uiState.estado,
                ultimoEstado = uiState.ultimoEstado
            )

            // 4. Representação Visual dos Andares
            RepresentacaoAndares(
                conexao = uiState.conexao,
                estado = uiState.estado
            )

            // 5. Botões de Chamada
            BotoesChamada(
                conexao = uiState.conexao,
                enviandoChamada = uiState.enviandoChamada,
                onChamarAndar = { andar -> viewModel.chamarAndar(andar) }
            )

            // 6. Resultado da Última Chamada (com auto-hide de 5s)
            ResultadoChamadaSection(resultado = uiState.resultadoChamada)
        }
    }
}

@Composable
fun EnderecoSection(
    endereco: String,
    onEnderecoChange: (String) -> Unit,
    onConectar: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = endereco,
                onValueChange = onEnderecoChange,
                label = { Text("Endereço (host:porta)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    focusManager.clearFocus()
                    onConectar()
                })
            )

            Button(
                onClick = {
                    focusManager.clearFocus()
                    onConectar()
                },
                modifier = Modifier.height(56.dp)
            ) {
                Text("Conectar")
            }
        }

        Text(
            text = "Wokwi + emulador: 10.0.2.2:8180 • ESP32 real: IP do ESP32 (ex.: 192.168.0.50:80)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun IndicadorConexao(conexao: Conexao) {
    val (texto, corFundo, corTexto) = when (conexao) {
        Conexao.CONECTANDO -> Triple("Conectando...", Color(0xFFE0E0E0), Color(0xFF424242))
        Conexao.CONECTADO -> Triple("Conectado", Color(0xFFE8F5E9), Color(0xFF2E7D32))
        Conexao.PERDIDA -> Triple("Conexão perdida", Color(0xFFFFEBEE), Color(0xFFC62828))
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = corFundo
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .height(12.dp)
                    .width(12.dp)
                    .background(corTexto, shape = CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = texto,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = corTexto
            )
        }
    }
}

@Composable
fun CartaoEstado(
    conexao: Conexao,
    estado: EstadoElevador?,
    ultimoEstado: EstadoElevador?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Estado do Elevador",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (conexao == Conexao.CONECTADO && estado != null) {
                when (estado.estado) {
                    "PARADO" -> {
                        Text(
                            text = "Parado no andar ${estado.andar}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    "MOVENDO" -> {
                        val textoMovimento = if (estado.destino == 2) {
                            "Subindo para o andar 2"
                        } else {
                            "Descendo para o andar 1"
                        }
                        Text(
                            text = textoMovimento,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    "SEM_REFERENCIA" -> {
                        Text(
                            text = "Aguardando referência: posicione a cabine no andar 1 e pressione o botão físico Chamar 1",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD84315)
                        )
                    }
                    else -> {
                        Text(
                            text = "Estado desconhecido",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            } else {
                Text(
                    text = "Estado desconhecido",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )

                if (ultimoEstado != null) {
                    val descUltimo = formatarEstado(ultimoEstado)
                    Text(
                        text = "Último estado conhecido: $descUltimo",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }
            }
        }
    }
}

private fun formatarEstado(est: EstadoElevador): String {
    return when (est.estado) {
        "PARADO" -> "Parado no andar ${est.andar}"
        "MOVENDO" -> if (est.destino == 2) "Subindo para andar 2" else "Descendo para andar 1"
        "SEM_REFERENCIA" -> "Sem referência"
        else -> est.estado
    }
}

@Composable
fun RepresentacaoAndares(
    conexao: Conexao,
    estado: EstadoElevador?
) {
    val isParado = conexao == Conexao.CONECTADO && estado?.estado == "PARADO"
    val isMovendo = conexao == Conexao.CONECTADO && estado?.estado == "MOVENDO"
    val andarAtual = if (isParado) estado!!.andar else null
    val destino = if (isMovendo) estado!!.destino else null

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Andares",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Andar 2
            BoxAndar(
                numeroAndar = 2,
                destacado = (andarAtual == 2)
            )

            // Espaço intermediário para indicação de movimento por seta
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isMovendo && destino != null) {
                    val seta = if (destino == 2) "↑ Subindo" else "↓ Descendo"
                    Text(
                        text = seta,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Andar 1
            BoxAndar(
                numeroAndar = 1,
                destacado = (andarAtual == 1)
            )
        }
    }
}

@Composable
fun BoxAndar(numeroAndar: Int, destacado: Boolean) {
    Surface(
        modifier = Modifier
            .fillMaxWidth(0.85f)
            .height(48.dp),
        shape = RoundedCornerShape(8.dp),
        color = if (destacado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (destacado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "Andar $numeroAndar",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (destacado) FontWeight.Bold else FontWeight.Normal,
                color = if (destacado) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun BotoesChamada(
    conexao: Conexao,
    enviandoChamada: Boolean,
    onChamarAndar: (Int) -> Unit
) {
    val habilitado = (conexao == Conexao.CONECTADO && !enviandoChamada)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = { onChamarAndar(1) },
            enabled = habilitado,
            modifier = Modifier
                .weight(1f)
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text("Chamar andar 1", fontWeight = FontWeight.Bold)
        }

        Button(
            onClick = { onChamarAndar(2) },
            enabled = habilitado,
            modifier = Modifier
                .weight(1f)
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text("Chamar andar 2", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ResultadoChamadaSection(resultado: ResultadoUi?) {
    var visivel by remember { mutableStateOf(false) }

    LaunchedEffect(resultado) {
        if (resultado != null) {
            visivel = true
            delay(5000)
            visivel = false
        } else {
            visivel = false
        }
    }

    if (visivel && resultado != null) {
        val (corFundo, corTexto) = when (resultado.tipo) {
            TipoResultado.SUCESSO -> Pair(Color(0xFFE8F5E9), Color(0xFF2E7D32))
            TipoResultado.INFORMATIVA -> Pair(Color(0xFFE3F2FD), Color(0xFF1565C0))
            TipoResultado.RECUSA -> Pair(Color(0xFFFFEBEE), Color(0xFFC62828))
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = corFundo,
            border = BorderStroke(1.dp, corTexto)
        ) {
            Text(
                text = resultado.mensagem,
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = corTexto
            )
        }
    }
}
