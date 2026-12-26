package io.github.invisibleting.logos.data

import java.text.Normalizer

/** Un libro de la Biblia. [numero] va de 1 (Génesis) a 66 (Apocalipsis). */
data class Libro(
    val numero: Int,
    val nombre: String,
    val abrev: String,
    val capitulos: Int,
    val grupo: String,
) {
    val antiguo: Boolean get() = numero <= 39
}

/** Una referencia a un pasaje: libro, capítulo y versículos (opcional). */
data class Referencia(
    val libro: Int,
    val capitulo: Int,
    val desde: Int = 0,
    val hasta: Int = 0,
) {
    val texto: String
        get() {
            val l = Libros.porNumero(libro)?.nombre ?: "?"
            return when {
                desde <= 0 -> "$l $capitulo"
                hasta > desde -> "$l $capitulo:$desde-$hasta"
                else -> "$l $capitulo:$desde"
            }
        }
    val corto: String
        get() {
            val l = Libros.porNumero(libro)?.abrev ?: "?"
            return when {
                desde <= 0 -> "$l $capitulo"
                hasta > desde -> "$l $capitulo:$desde-$hasta"
                else -> "$l $capitulo:$desde"
            }
        }
}

object Libros {
    val todos: List<Libro> = listOf(
        Libro(1, "Génesis", "Gn", 50, "Pentateuco"),
        Libro(2, "Éxodo", "Éx", 40, "Pentateuco"),
        Libro(3, "Levítico", "Lv", 27, "Pentateuco"),
        Libro(4, "Números", "Nm", 36, "Pentateuco"),
        Libro(5, "Deuteronomio", "Dt", 34, "Pentateuco"),
        Libro(6, "Josué", "Jos", 24, "Históricos"),
        Libro(7, "Jueces", "Jue", 21, "Históricos"),
        Libro(8, "Rut", "Rt", 4, "Históricos"),
        Libro(9, "1 Samuel", "1S", 31, "Históricos"),
        Libro(10, "2 Samuel", "2S", 24, "Históricos"),
        Libro(11, "1 Reyes", "1R", 22, "Históricos"),
        Libro(12, "2 Reyes", "2R", 25, "Históricos"),
        Libro(13, "1 Crónicas", "1Cr", 29, "Históricos"),
        Libro(14, "2 Crónicas", "2Cr", 36, "Históricos"),
        Libro(15, "Esdras", "Esd", 10, "Históricos"),
        Libro(16, "Nehemías", "Neh", 13, "Históricos"),
        Libro(17, "Ester", "Est", 10, "Históricos"),
        Libro(18, "Job", "Job", 42, "Poéticos"),
        Libro(19, "Salmos", "Sal", 150, "Poéticos"),
        Libro(20, "Proverbios", "Pr", 31, "Poéticos"),
        Libro(21, "Eclesiastés", "Ec", 12, "Poéticos"),
        Libro(22, "Cantares", "Cnt", 8, "Poéticos"),
        Libro(23, "Isaías", "Is", 66, "Profetas mayores"),
        Libro(24, "Jeremías", "Jer", 52, "Profetas mayores"),
        Libro(25, "Lamentaciones", "Lm", 5, "Profetas mayores"),
        Libro(26, "Ezequiel", "Ez", 48, "Profetas mayores"),
        Libro(27, "Daniel", "Dn", 12, "Profetas mayores"),
        Libro(28, "Oseas", "Os", 14, "Profetas menores"),
        Libro(29, "Joel", "Jl", 3, "Profetas menores"),
        Libro(30, "Amós", "Am", 9, "Profetas menores"),
        Libro(31, "Abdías", "Abd", 1, "Profetas menores"),
        Libro(32, "Jonás", "Jon", 4, "Profetas menores"),
        Libro(33, "Miqueas", "Mi", 7, "Profetas menores"),
        Libro(34, "Nahúm", "Nah", 3, "Profetas menores"),
        Libro(35, "Habacuc", "Hab", 3, "Profetas menores"),
        Libro(36, "Sofonías", "Sof", 3, "Profetas menores"),
        Libro(37, "Hageo", "Hag", 2, "Profetas menores"),
        Libro(38, "Zacarías", "Zac", 14, "Profetas menores"),
        Libro(39, "Malaquías", "Mal", 4, "Profetas menores"),
        Libro(40, "Mateo", "Mt", 28, "Evangelios"),
        Libro(41, "Marcos", "Mr", 16, "Evangelios"),
        Libro(42, "Lucas", "Lc", 24, "Evangelios"),
        Libro(43, "Juan", "Jn", 21, "Evangelios"),
        Libro(44, "Hechos", "Hch", 28, "Historia"),
        Libro(45, "Romanos", "Ro", 16, "Cartas de Pablo"),
        Libro(46, "1 Corintios", "1Co", 16, "Cartas de Pablo"),
        Libro(47, "2 Corintios", "2Co", 13, "Cartas de Pablo"),
        Libro(48, "Gálatas", "Gá", 6, "Cartas de Pablo"),
        Libro(49, "Efesios", "Ef", 6, "Cartas de Pablo"),
        Libro(50, "Filipenses", "Fil", 4, "Cartas de Pablo"),
        Libro(51, "Colosenses", "Col", 4, "Cartas de Pablo"),
        Libro(52, "1 Tesalonicenses", "1Ts", 5, "Cartas de Pablo"),
        Libro(53, "2 Tesalonicenses", "2Ts", 3, "Cartas de Pablo"),
        Libro(54, "1 Timoteo", "1Ti", 6, "Cartas de Pablo"),
        Libro(55, "2 Timoteo", "2Ti", 4, "Cartas de Pablo"),
        Libro(56, "Tito", "Tit", 3, "Cartas de Pablo"),
        Libro(57, "Filemón", "Flm", 1, "Cartas de Pablo"),
        Libro(58, "Hebreos", "He", 13, "Cartas generales"),
        Libro(59, "Santiago", "Stg", 5, "Cartas generales"),
        Libro(60, "1 Pedro", "1P", 5, "Cartas generales"),
        Libro(61, "2 Pedro", "2P", 3, "Cartas generales"),
        Libro(62, "1 Juan", "1Jn", 5, "Cartas generales"),
        Libro(63, "2 Juan", "2Jn", 1, "Cartas generales"),
        Libro(64, "3 Juan", "3Jn", 1, "Cartas generales"),
        Libro(65, "Judas", "Jud", 1, "Cartas generales"),
        Libro(66, "Apocalipsis", "Ap", 22, "Profecía"),
    )

    fun porNumero(n: Int): Libro? = todos.getOrNull(n - 1)

    /** Nombres alternativos que la gente escribe al buscar o importar. */
    private val alias: Map<String, Int> = buildMap {
        todos.forEach { l ->
            put(plano(l.nombre).replace(" ", ""), l.numero)
            put(plano(l.abrev).replace(" ", ""), l.numero)
        }
        val extra = mapOf(
            "gen" to 1, "ex" to 2, "exo" to 2, "lev" to 3, "num" to 4, "deut" to 5, "deu" to 5,
            "jue" to 7, "juec" to 7, "1sam" to 9, "2sam" to 10, "1sa" to 9, "2sa" to 10,
            "1rey" to 11, "2rey" to 12, "1re" to 11, "2re" to 12, "1cro" to 13, "2cro" to 14,
            "esdr" to 15, "nehe" to 16, "sl" to 19, "salmo" to 19, "prov" to 20, "pro" to 20,
            "ecl" to 21, "cant" to 22, "cantar" to 22, "cantardeloscantares" to 22, "ct" to 22,
            "isa" to 23, "jr" to 24, "lam" to 25, "eze" to 26, "ezeq" to 26, "dan" to 27,
            "ose" to 28, "joe" to 29, "amo" to 30, "abdi" to 31, "jns" to 32, "miq" to 33,
            "nahum" to 34, "na" to 34, "habac" to 35, "sofo" to 36, "hage" to 37, "zaca" to 38,
            "mala" to 39, "mat" to 40, "mc" to 41, "mar" to 41, "marc" to 41, "luc" to 42,
            "lu" to 42, "jua" to 43, "hech" to 44, "hec" to 44, "hechos" to 44, "rom" to 45,
            "1cor" to 46, "2cor" to 47, "gal" to 48, "efe" to 49, "flp" to 50, "filip" to 50,
            "colo" to 51, "1tes" to 52, "2tes" to 53, "1tim" to 54, "2tim" to 55, "tt" to 56,
            "filem" to 57, "fm" to 57, "heb" to 58, "sant" to 59, "san" to 59, "stgo" to 59,
            "1pe" to 60, "2pe" to 61, "1ped" to 60, "2ped" to 61, "1jua" to 62, "2jua" to 63,
            "3jua" to 64, "juda" to 65, "apoc" to 66, "apo" to 66, "rev" to 66,
            // nombres en inglés, por si un archivo importado los trae
            "genesis" to 1, "exodus" to 2, "leviticus" to 3, "numbers" to 4, "deuteronomy" to 5,
            "joshua" to 6, "judges" to 7, "ruth" to 8, "1samuel" to 9, "2samuel" to 10,
            "1kings" to 11, "2kings" to 12, "1chronicles" to 13, "2chronicles" to 14, "ezra" to 15,
            "nehemiah" to 16, "esther" to 17, "psalms" to 19, "psalm" to 19, "proverbs" to 20,
            "ecclesiastes" to 21, "songofsolomon" to 22, "songofsongs" to 22, "isaiah" to 23,
            "jeremiah" to 24, "lamentations" to 25, "ezekiel" to 26, "hosea" to 28,
            "amos" to 30, "obadiah" to 31, "jonah" to 32, "micah" to 33, "habakkuk" to 35,
            "zephaniah" to 36, "haggai" to 37, "zechariah" to 38, "malachi" to 39,
            "matthew" to 40, "mark" to 41, "luke" to 42, "john" to 43, "acts" to 44,
            "romans" to 45, "1corinthians" to 46, "2corinthians" to 47, "galatians" to 48,
            "ephesians" to 49, "philippians" to 50, "colossians" to 51, "1thessalonians" to 52,
            "2thessalonians" to 53, "1timothy" to 54, "2timothy" to 55, "titus" to 56,
            "philemon" to 57, "hebrews" to 58, "james" to 59, "1peter" to 60, "2peter" to 61,
            "1john" to 62, "2john" to 63, "3john" to 64, "jude" to 65, "revelation" to 66,
        )
        putAll(extra)
    }

    /** Busca un libro por nombre, abreviatura o número escrito como texto. */
    fun buscar(nombre: String): Int? {
        val k = plano(nombre)
            .replace("primera", "1").replace("primero", "1").replace("segunda", "2")
            .replace("segundo", "2").replace("tercera", "3").replace(" ", "")
            .replace(".", "")
        if (k.isEmpty()) return null
        k.toIntOrNull()?.let { return it.takeIf { n -> n in 1..66 } }
        alias[k]?.let { return it }
        // prefijo único: "genes" → Génesis
        val candidatos = todos.filter { plano(it.nombre).replace(" ", "").startsWith(k) }
        return if (candidatos.size == 1) candidatos[0].numero else null
    }

    /** Lee referencias como "Jn 3:16", "Juan 3:16-18", "Sal 23" o "1 Co 13:4". */
    fun leerReferencia(texto: String): Referencia? {
        val t = texto.trim()
        val m = Regex("""^(\d?\s*[\p{L}. ]+?)\s*(\d+)(?:\s*[:.,]\s*(\d+)(?:\s*[-–]\s*(\d+))?)?$""").find(t)
            ?: return null
        val libro = buscar(m.groupValues[1]) ?: return null
        val cap = m.groupValues[2].toIntOrNull() ?: return null
        val desde = m.groupValues[3].toIntOrNull() ?: 0
        val hasta = m.groupValues[4].toIntOrNull() ?: 0
        val max = porNumero(libro)?.capitulos ?: return null
        if (cap !in 1..max) return null
        return Referencia(libro, cap, desde, hasta)
    }
}

/** Minúsculas y sin acentos: así "Jesús" y "jesus" se encuentran igual. */
fun plano(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .replace('ñ', 'n')
