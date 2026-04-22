package com.example.ej26cardexroom

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ej26cardexroom.data.local.AppDatabase
import com.example.ej26cardexroom.data.local.CardexDetalle
import com.example.ej26cardexroom.data.local.CardexRepository
import com.example.ej26cardexroom.data.local.MateriaEntity
import com.example.ej26cardexroom.viewmodel.CardexViewModel
import com.example.ej26cardexroom.viewmodel.ModoFiltro
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: CardexViewModel by viewModels {
        val db = AppDatabase.getDatabase(this)
        val repository = CardexRepository(
            materiaDao = db.materiaDao(),
            cardexDao = db.cardexDao()
        )
        CardexViewModel.Factory(repository)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CardexScreen(viewModel = viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardexScreen(
    viewModel: CardexViewModel = viewModel()
) {
    val materias by viewModel.materias.collectAsStateWithLifecycle()
    val registros by viewModel.registros.collectAsStateWithLifecycle()
    val faltantes by viewModel.materiasFaltantes.collectAsStateWithLifecycle()
    val creditosTotales by viewModel.creditosAprobados.collectAsStateWithLifecycle()
    val promedio by viewModel.promedio.collectAsStateWithLifecycle()
    val modoFiltro by viewModel.modoFiltro.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var semestreFiltroTexto by remember { mutableStateOf("") }

    // --- LÓGICA DE CRÉDITOS DINÁMICOS SEGÚN EL FILTRO ---
    val (creditosAMostrar, etiquetaCreditos) = when (modoFiltro) {
        ModoFiltro.FALTANTES -> {
            faltantes.sumOf { it.creditos } to "Créditos por cursar"
        }
        ModoFiltro.POR_SEMESTRE -> {
            registros.sumOf { it.creditos } to "Créditos del semestre"
        }
        ModoFiltro.TODOS -> {
            creditosTotales to "Créditos aprobados"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mi Cárdex Escolar", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            val context = LocalContext.current

            Spacer(modifier = Modifier.height(8.dp))

            FormularioCardex(
                materias = materias,
                materiaSeleccionada = viewModel.materiaSeleccionada,
                semestreCursado = viewModel.semestreCursado,
                anio = viewModel.anio,
                periodo = viewModel.periodo,
                calificacion = viewModel.calificacion,
                editando = viewModel.editandoId != null,
                onMateriaSeleccionada = { viewModel.seleccionarMateria(it) },
                onSemestreChange = { viewModel.semestreCursado = it },
                onAnioChange = { viewModel.anio = it },
                onPeriodoChange = { viewModel.periodo = it },
                onCalificacionChange = { viewModel.calificacion = it },
                onGuardar = {
                    scope.launch {
                        val mensaje = viewModel.guardar()
                        Toast.makeText(context, mensaje, Toast.LENGTH_SHORT).show()
                    }
                },
                onLimpiar = { viewModel.limpiarFormulario() }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Se pasan los créditos calculados y la etiqueta correspondiente
            ResumenCard(
                creditos = creditosAMostrar,
                promedio = promedio,
                tituloCreditos = etiquetaCreditos
            )

            Spacer(modifier = Modifier.height(16.dp))

            FiltrosCard(
                modoFiltro = modoFiltro,
                semestreFiltroTexto = semestreFiltroTexto,
                onModoSeleccionado = { viewModel.setModoFiltro(it) },
                onSemestreFiltroChange = {
                    semestreFiltroTexto = it
                    viewModel.setSemestreFiltro(it)
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            val tituloSeccion = when (modoFiltro) {
                ModoFiltro.FALTANTES -> "Materias por cursar"
                ModoFiltro.POR_SEMESTRE -> "Registros - Semestre $semestreFiltroTexto"
                else -> "Todos los registros"
            }

            Text(
                text = tituloSeccion,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (modoFiltro == ModoFiltro.FALTANTES) {
                ListaFaltantes(faltantes)
            } else {
                ListaRegistros(
                    registros = registros,
                    onEditar = { viewModel.cargarParaEditar(it) },
                    onEliminar = { viewModel.eliminar(it) }
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormularioCardex(
    materias: List<MateriaEntity>,
    materiaSeleccionada: MateriaEntity?,
    semestreCursado: String,
    anio: String,
    periodo: String,
    calificacion: String,
    editando: Boolean,
    onMateriaSeleccionada: (MateriaEntity) -> Unit,
    onSemestreChange: (String) -> Unit,
    onAnioChange: (String) -> Unit,
    onPeriodoChange: (String) -> Unit,
    onCalificacionChange: (String) -> Unit,
    onGuardar: () -> Unit,
    onLimpiar: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = if (editando) "Editar Registro" else "Agregar a Cárdex",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = it }
            ) {
                OutlinedTextField(
                    value = materiaSeleccionada?.let { "${it.clave} - ${it.nombre}" } ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Selecciona Materia") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )

                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    materias.forEach { materia ->
                        DropdownMenuItem(
                            text = { Text("${materia.clave} - ${materia.nombre}") },
                            onClick = {
                                onMateriaSeleccionada(materia)
                                expanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = semestreCursado,
                    onValueChange = onSemestreChange,
                    label = { Text("Semestre") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = anio,
                    onValueChange = onAnioChange,
                    label = { Text("Año") },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text("Período", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = periodo == "Enero-Junio",
                    onClick = { onPeriodoChange("Enero-Junio") },
                    label = { Text("Ene-Jun") }
                )
                FilterChip(
                    selected = periodo == "Agosto-Diciembre",
                    onClick = { onPeriodoChange("Agosto-Diciembre") },
                    label = { Text("Ago-Dic") }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = calificacion,
                onValueChange = onCalificacionChange,
                label = { Text("Calificación (0-100)") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onLimpiar) {
                    Text("Cancelar")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = onGuardar) {
                    Text(if (editando) "Actualizar" else "Guardar")
                }
            }
        }
    }
}

@Composable
fun ResumenCard(creditos: Int, promedio: Double, tituloCreditos: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(tituloCreditos, style = MaterialTheme.typography.labelMedium)
                Text(
                    text = "$creditos",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "%.1f".format(promedio),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Text("Prom", color = Color.White, fontSize = 10.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FiltrosCard(
    modoFiltro: ModoFiltro,
    semestreFiltroTexto: String,
    onModoSeleccionado: (ModoFiltro) -> Unit,
    onSemestreFiltroChange: (String) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = modoFiltro == ModoFiltro.TODOS,
                onClick = { onModoSeleccionado(ModoFiltro.TODOS) },
                label = { Text("Todos") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = modoFiltro == ModoFiltro.POR_SEMESTRE,
                onClick = { onModoSeleccionado(ModoFiltro.POR_SEMESTRE) },
                label = { Text("Semestre") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = modoFiltro == ModoFiltro.FALTANTES,
                onClick = { onModoSeleccionado(ModoFiltro.FALTANTES) },
                label = { Text("Faltantes") },
                modifier = Modifier.weight(1f)
            )
        }

        if (modoFiltro == ModoFiltro.POR_SEMESTRE) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = semestreFiltroTexto,
                onValueChange = onSemestreFiltroChange,
                label = { Text("Escribe el número de semestre") },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun ListaRegistros(
    registros: List<CardexDetalle>,
    onEditar: (CardexDetalle) -> Unit,
    onEliminar: (CardexDetalle) -> Unit
) {
    if (registros.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            Text("No se encontraron registros.", color = Color.Gray)
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        registros.forEach { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.nombre,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Clave: ${item.materiaClave}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }

                        Surface(
                            color = if (item.calificacion >= 70)
                                MaterialTheme.colorScheme.primaryContainer
                            else
                                MaterialTheme.colorScheme.errorContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${item.calificacion}",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (item.calificacion >= 70)
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                else
                                    MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            InfoTag(label = "Créditos", value = "${item.creditos}")
                            InfoTag(label = "Cursado en", value = "Semestre ${item.semestreCursado}")
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            InfoTag(label = "Año", value = "${item.anio}")
                            InfoTag(label = "Período", value = item.periodo)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { onEditar(item) }) {
                            Text("Editar")
                        }
                        TextButton(
                            onClick = { onEliminar(item) },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Eliminar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InfoTag(label: String, value: String) {
    Row {
        Text(text = "$label: ", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        Text(text = value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ListaFaltantes(faltantes: List<MateriaEntity>) {
    if (faltantes.isEmpty()) {
        Text("¡Has completado todas las materias!", modifier = Modifier.padding(16.dp))
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        faltantes.forEach { materia ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = materia.nombre, fontWeight = FontWeight.Bold)
                        Text(text = "Semestre sugerido: ${materia.semestrePlan}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        text = "${materia.creditos} pts",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}