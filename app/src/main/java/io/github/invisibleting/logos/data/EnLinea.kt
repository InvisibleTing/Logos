package io.github.invisibleting.logos.data

/**
 * Versiones con derechos de autor que no pueden venir dentro de la app. Se abren en YouVersion
 * (bible.com), que tiene permiso de las editoriales para mostrarlas. Logos no guarda ese texto.
 */
data class VersionEnLinea(val id: Int, val codigo: String, val nombre: String)

object EnLinea {
    val versiones = listOf(
        VersionEnLinea(149, "RVR1960", "Reina-Valera 1960"),
        VersionEnLinea(89, "LBLA", "La Biblia de las Américas"),
        VersionEnLinea(128, "NVI", "Nueva Versión Internacional"),
        VersionEnLinea(127, "NTV", "Nueva Traducción Viviente"),
        VersionEnLinea(103, "NBLA", "Nueva Biblia de las Américas"),
        VersionEnLinea(146, "RVC", "Reina Valera Contemporánea"),
        VersionEnLinea(1782, "RVA2015", "Reina Valera Actualizada"),
        VersionEnLinea(176, "TLA", "Traducción en Lenguaje Actual"),
    )

    private val usfm = ("GEN EXO LEV NUM DEU JOS JDG RUT 1SA 2SA 1KI 2KI 1CH 2CH EZR NEH EST JOB PSA PRO ECC SNG " +
        "ISA JER LAM EZK DAN HOS JOL AMO OBA JON MIC NAM HAB ZEP HAG ZEC MAL " +
        "MAT MRK LUK JHN ACT ROM 1CO 2CO GAL EPH PHP COL 1TH 2TH 1TI 2TI TIT PHM HEB JAS " +
        "1PE 2PE 1JN 2JN 3JN JUD REV").split(" ")

    /** Con versículos salteados abre el capítulo entero, porque el enlace solo admite un tramo seguido. */
    fun enlace(v: VersionEnLinea, libro: Int, capitulo: Int, versiculos: List<Int>): String {
        val orden = versiculos.sorted()
        val seguidos = orden.isNotEmpty() && orden.last() - orden.first() == orden.size - 1
        val tramo = when {
            !seguidos -> ""
            orden.size == 1 -> ".${orden.first()}"
            else -> ".${orden.first()}-${orden.last()}"
        }
        return "https://www.bible.com/es/bible/${v.id}/${usfm[libro - 1]}.$capitulo$tramo"
    }
}
