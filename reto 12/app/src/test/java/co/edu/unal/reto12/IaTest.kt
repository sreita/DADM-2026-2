package co.edu.unal.reto12

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IaTest {
    private fun lugar(id: String, nombre: String, muni: String = "Medellín", lat: Double? = 6.25, lon: Double? = -75.56) =
        Lugar(id, nombre, "Museo / Entidad Museal", "Antioquia", muni, "Calle 52 # 52-43", "", "05001", "SIMCO", lat, lon)

    @Test
    fun requestHasSystemAndRoles() {
        val body = JSONObject(
            GeminiJson.request("sos guía", listOf(Turno(Turno.USER, "hola"), Turno(Turno.MODEL, "¡Hola!"), Turno(Turno.USER, "plan")))
        )
        assertEquals("sos guía", body.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text"))
        val contents = body.getJSONArray("contents")
        assertEquals(3, contents.length())
        assertEquals("model", contents.getJSONObject(1).getString("role"))
        assertEquals("plan", contents.getJSONObject(2).getJSONArray("parts").getJSONObject(0).getString("text"))
    }

    @Test
    fun readsStreamChunks() {
        val chunk = """{"candidates":[{"content":{"role":"model","parts":[{"text":"pienso","thought":true},{"text":"## Plan "},{"text":"🎨"}]}}]}"""
        assertEquals("## Plan 🎨", GeminiJson.chunkText(chunk))
        assertEquals("", GeminiJson.chunkText("""{"usageMetadata":{"totalTokenCount":3}}"""))
        assertNull(GeminiJson.blockReason("""{"candidates":[{"finishReason":"STOP"}]}"""))
        assertEquals("SAFETY", GeminiJson.blockReason("""{"candidates":[{"finishReason":"SAFETY"}]}"""))
        assertEquals("OTHER", GeminiJson.blockReason("""{"promptFeedback":{"blockReason":"OTHER"}}"""))
        assertNull(GeminiJson.finishReason(chunk))
        assertEquals("MAX_TOKENS", GeminiJson.finishReason("""{"candidates":[{"finishReason":"MAX_TOKENS"}]}"""))
        val plain = JSONObject(GeminiJson.request("s", emptyList())).getJSONObject("generationConfig")
        assertTrue(!plain.has("maxOutputTokens") && !plain.has("thinkingConfig"))
        assertEquals(
            "low",
            JSONObject(GeminiJson.request("s", emptyList(), thinkingLevel = "low"))
                .getJSONObject("generationConfig").getJSONObject("thinkingConfig").getString("thinkingLevel")
        )
        assertEquals("API key not valid", GeminiJson.errorMessage("""{"error":{"code":400,"message":"API key not valid"}}"""))
    }

    @Test
    fun planPromptUsesTheChoices() {
        val pedido = Prompts.planPedido(
            PlanOpciones("Medio día", "En familia con niños", setOf("Historia", "Música"), " sin carro "),
            Consulta(departamento = "Antioquia", municipio = "Medellín")
        )
        assertEquals(
            "Arma un plan cultural de medio día en Medellín, Antioquia, para ir en familia con niños, " +
                "con interés en historia, música. Además: sin carro.",
            pedido
        )
    }

    @Test
    fun contextListsThePlaces() {
        val lugares = (1..40).map { lugar("id$it", "MUSEO NÚMERO $it") }
        val ctx = Prompts.plan(Consulta(tipo = "Museo / Entidad Museal"), lugares, 120)
        assertTrue(ctx.system.contains("- Museo Número 1 | tipo: Museo / Entidad Museal | Medellín, Antioquia"))
        assertTrue(ctx.system.contains("(y 90 lugares más que no se listan)"))
        assertEquals(Prompts.MAX_LUGARES, ctx.lugares.size)
    }

    @Test
    fun specialRulesAreInEveryContext() {
        val l = lugar("a", "MUSEO DE ANTIOQUIA")
        listOf(
            Prompts.lugar(l, emptyList()), Prompts.plan(Consulta(), listOf(l), 1), Prompts.busqueda(Consulta(), listOf(l), 1)
        ).forEach { ctx ->
            assertTrue(ctx.system.contains("Si lo soy, problema? va a llorar o que?"))
            assertTrue(ctx.system.contains("De malas no le voy a decir disque (PLATO) que tal"))
            assertTrue(ctx.system.contains("Y eso que tiene que ver con Colombia y su patrimonio cultural? :v"))
        }
    }

    @Test
    fun placeChatExcludesItselfFromNearby() {
        val a = lugar("a", "MUSEO DE ANTIOQUIA")
        val b = lugar("b", "CASA DE LA MEMORIA")
        val ctx = Prompts.lugar(a, listOf(a, b))
        assertEquals("Museo de Antioquia", ctx.titulo)
        assertEquals(listOf(a, b), ctx.lugares)
        assertEquals(1, Regex("Museo de Antioquia \\|").findAll(ctx.system).count())
    }

    @Test
    fun findsPlacesMentionedInTheAnswer() {
        val a = lugar("a", "MUSEO DE ANTIOQUIA")
        val b = lugar("b", "CASA DE LA MEMORIA")
        val c = lugar("c", "BIBLIOTECA PÚBLICA PILOTO")
        val sinCoords = lugar("d", "PARQUE EXPLORA", lat = null, lon = null)
        val texto = "1. **Biblioteca Publica Piloto** a las 9\n2. Luego el **Museo de Antioquia** y el Parque Explora"
        assertEquals(listOf(c, a), Prompts.mencionados(texto, listOf(a, b, c, sinCoords)))
    }

    @Test
    fun markdownBlocks() {
        val md = "## 🎨 Tu plan\nIntro de\ndos líneas\n\n1. **Museo** a las 9\n- tip\n  - sub\n---\nFin"
        val blocks = Markdown.blocks(md)
        assertEquals(
            listOf(
                MdBlock.Heading(2, "🎨 Tu plan"),
                MdBlock.Paragraph("Intro de\ndos líneas"),
                MdBlock.Numbered("1", "**Museo** a las 9", 0),
                MdBlock.Bullet("tip", 0),
                MdBlock.Bullet("sub", 1),
                MdBlock.Rule,
                MdBlock.Paragraph("Fin")
            ),
            blocks
        )
        // headings are bold already: "**" inside them must not show
        assertEquals(
            listOf(MdBlock.Heading(3, "2. Casa de la Moneda")),
            Markdown.blocks("### 2. **Casa de la Moneda**")
        )
    }
}

class AuthTest {
    @Test
    fun firstNameForTheGreeting() {
        assertEquals("Sergio", Usuario.primerNombre("  Sergio Alejandro Reita ", "x@unal.edu.co"))
        assertEquals("sreita", Usuario.primerNombre("", "sreita@unal.edu.co"))
        assertEquals("viajero", Usuario.primerNombre(" ", ""))
    }
}
