package co.edu.unal.reto12

/** The options the user picks to ask for a cultural plan. */
data class PlanOpciones(
    val duracion: String = DURACIONES[1],
    val compania: String = COMPANIAS[0],
    val intereses: Set<String> = emptySet(),
    val extra: String = ""
) {
    companion object {
        val DURACIONES = listOf("2 horas", "Medio día", "Día completo", "Fin de semana")
        val COMPANIAS = listOf("Solo/a", "En pareja", "Con amigos", "En familia con niños", "Con turistas extranjeros")
        val INTERESES = listOf("Historia", "Arte", "Música", "Arqueología", "Arquitectura", "Literatura", "Cine", "Teatro y danza")
    }
}

/** What a chat is about (a whole search, one place, or a generated plan). */
data class ChatContexto(
    val titulo: String,
    val subtitulo: String,
    val emoji: String,
    val system: String,
    val sugerencias: List<String>,
    /** Places the answers can link to the map. */
    val lugares: List<Lugar>
)

/** Builds the prompts sent to Gemini from the data of datos.gov.co. */
object Prompts {
    const val MAX_LUGARES = 30

    /**
     * Fixed replies the app owner wants (checked in this order). Recommending where to eat or
     * which typical dish to try is fine; only recipes are refused.
     */
    const val REGLAS_ESPECIALES =
        "REGLAS ESPECIALES (tienen prioridad sobre todo lo demás; en estos casos responde SOLO la frase indicada, " +
            "sin agregar nada más, sin comillas y sin emojis extra):\n" +
            "1. Si el usuario te llama \"IA atrevida\" (o \"atrevida\"), responde exactamente: " +
            "Si lo soy, problema? va a llorar o que?\n" +
            "2. Si el usuario pide una receta o cómo preparar/cocinar una comida, responde exactamente: " +
            "De malas no le voy a decir disque (PLATO) que tal — reemplazando (PLATO) por el plato que pidió, " +
            "por ejemplo: De malas no le voy a decir disque pie de manzana que tal. " +
            "(Recomendar qué comida típica probar o dónde comer cerca de un lugar SÍ está permitido; solo las recetas no.)\n" +
            "3. Si la pregunta no tiene nada que ver con Colombia, su cultura, su patrimonio, el turismo cultural " +
            "o lo que se está haciendo en la app, responde exactamente: " +
            "Y eso que tiene que ver con Colombia y su patrimonio cultural? :v"

    private const val PERSONA =
        "Eres \"Guía Cultural\", un guía turístico colombiano, cálido y entusiasta, experto en el patrimonio " +
            "cultural de Colombia. Respondes SIEMPRE en español de Colombia, con frases cortas, en Markdown sencillo " +
            "(títulos con ##, listas con -, **negritas**). Usa algunos emojis, sin exagerar. " +
            "Los lugares de la lista vienen del catálogo oficial de datos abiertos (datos.gov.co, Ministerio de las Culturas). " +
            "Cuando recomiendes un lugar de la lista, escribe su nombre EXACTAMENTE como aparece. " +
            "No inventes direcciones, horarios ni precios: si no los sabes con certeza, sugiere confirmarlos antes de ir.\n\n" +
            REGLAS_ESPECIALES


    fun lugarLinea(l: Lugar): String = buildString {
        append("- ").append(l.nombre.prettyName())
        if (l.tipo.isNotBlank()) append(" | tipo: ").append(l.tipo)
        val sitio = listOf(l.municipio, l.departamento).filter { it.isNotBlank() }.distinct().joinToString(", ")
        if (sitio.isNotBlank()) append(" | ").append(sitio)
        if (l.direccion.isNotBlank()) append(" | dirección: ").append(l.direccion)
        if (l.descripcion.isNotBlank()) append(" | ").append(l.descripcion.take(160))
    }

    fun consultaTexto(c: Consulta): String {
        val partes = mutableListOf<String>()
        partes += if (c.tipo.isNotBlank()) "tipo \"${c.tipo}\"" else "todos los tipos de lugar"
        partes += listOf(c.municipio, c.departamento).filter { it.isNotBlank() }.joinToString(", ")
            .ifBlank { "toda Colombia" }
        if (c.nombre.isNotBlank()) partes += "nombre que contiene \"${c.nombre}\""
        return partes.joinToString(", ")
    }

    private fun listado(lugares: List<Lugar>, total: Int): String = buildString {
        val shown = lugares.take(MAX_LUGARES)
        shown.forEach { appendLine(lugarLinea(it)) }
        if (total > shown.size) append("(y ${total - shown.size} lugares más que no se listan)")
    }

    /** Chat about the current search results. */
    fun busqueda(c: Consulta, lugares: List<Lugar>, total: Int): ChatContexto {
        val donde = listOf(c.municipio, c.departamento).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Colombia" }
        val system = "$PERSONA\n\nEl usuario buscó: ${consultaTexto(c)}. Hay $total resultados. Estos son los lugares:\n" +
            listado(lugares, total)
        return ChatContexto(
            titulo = "Guía Cultural",
            subtitulo = "Sobre tu búsqueda en $donde",
            emoji = "✨",
            system = system,
            sugerencias = listOf(
                "¿Cuáles 3 me recomiendas y por qué?",
                "¿Qué lugar es ideal para ir con niños?",
                "Cuéntame algo curioso de alguno",
                "¿Qué comida típica pruebo cerca?"
            ),
            lugares = lugares.take(MAX_LUGARES)
        )
    }

    /** Chat about one place; the other results are given as "nearby" options. */
    fun lugar(l: Lugar, otros: List<Lugar>): ChatContexto {
        val cerca = otros.filter { it.id != l.id }.take(12)
        val system = buildString {
            append(PERSONA)
            append("\n\nEl usuario quiere saber sobre este lugar:\n")
            appendLine(lugarLinea(l))
            if (l.fuente.isNotBlank()) appendLine("Fuente del registro: ${l.fuente}")
            if (cerca.isNotEmpty()) {
                append("\nOtros lugares de su búsqueda (por si pide algo cerca o parecido):\n")
                cerca.forEach { appendLine(lugarLinea(it)) }
            }
        }
        return ChatContexto(
            titulo = l.nombre.prettyName(),
            subtitulo = l.tipo.ifBlank { "Lugar cultural" },
            emoji = l.style.emoji,
            system = system,
            sugerencias = listOf(
                "¿Qué puedo encontrar allí?",
                "Cuéntame su historia",
                "Dame tips para la visita",
                "¿Qué más visito cerca?"
            ),
            lugares = listOf(l) + cerca
        )
    }

    /** First message asking for a plan, built from the options the user picked. */
    fun planPedido(o: PlanOpciones, c: Consulta): String = buildString {
        val donde = listOf(c.municipio, c.departamento).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Colombia" }
        append("Arma un plan cultural de ${o.duracion.lowercase()} en $donde, para ir ${o.compania.lowercase()}")
        if (o.intereses.isNotEmpty()) append(", con interés en ${o.intereses.joinToString(", ") { it.lowercase() }}")
        append(".")
        if (o.extra.isNotBlank()) append(" Además: ${o.extra.trim()}.")
    }

    /** Context for the plan chat: the instructions say how the plan must look. */
    fun plan(c: Consulta, lugares: List<Lugar>, total: Int): ChatContexto {
        val system = "$PERSONA\n\nTu tarea es armar planes/itinerarios culturales usando PRINCIPALMENTE los lugares de esta " +
            "lista (búsqueda: ${consultaTexto(c)}):\n${listado(lugares, total)}\n\n" +
            "Formato del plan: un título con ## y un emoji; luego cada parada como lista numerada con la hora aproximada, " +
            "el nombre exacto en **negrita**, una frase de por qué vale la pena y un tip práctico. Agrupa las paradas " +
            "que estén en el mismo municipio para no viajar de más. Termina con una sección \"## Consejos\" de 2 o 3 viñetas. " +
            "Si la lista tiene pocos lugares adecuados, dilo y complementa con ideas generales (comida típica, " +
            "caminar por el centro), dejando claro que no vienen de la lista."
        return ChatContexto(
            titulo = "Plan cultural",
            subtitulo = consultaTexto(c),
            emoji = "🗓️",
            system = system,
            sugerencias = listOf("Hazlo más corto", "Cámbialo para un día de lluvia", "Agrega dónde almorzar", "¿Qué llevo?"),
            lugares = lugares.take(MAX_LUGARES)
        )
    }

    /** Places of [lugares] whose name appears in [texto] (to link them to the map). */
    fun mencionados(texto: String, lugares: List<Lugar>): List<Lugar> {
        val t = texto.sinTildes()
        return lugares
            .filter { it.hasCoords && it.nombre.length >= 4 && it.nombre.sinTildes() in t }
            .distinctBy { it.id }
            .sortedBy { t.indexOf(it.nombre.sinTildes()) }
    }
}

/** lowercase without accents, to compare names written by the model. */
fun String.sinTildes(): String =
    java.text.Normalizer.normalize(lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
