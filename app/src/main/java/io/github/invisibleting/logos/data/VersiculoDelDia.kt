package io.github.invisibleting.logos.data

import java.time.LocalDate

/**
 * Versículo del día. Solo se guardan las referencias; el texto sale de la versión que el usuario
 * esté leyendo, así funciona igual con la RV1909 o con una versión importada.
 */
object VersiculoDelDia {
    private val lista = listOf(
        "Jn 3:16", "Sal 23:1-3", "Fil 4:13", "Ro 8:28", "Pr 3:5-6", "Is 41:10", "Jer 29:11",
        "Mt 11:28-30", "Sal 46:1", "Jos 1:9", "Ro 12:2", "2Ti 1:7", "Sal 119:105", "Is 40:31",
        "Mt 6:33", "1Co 13:4-7", "Gá 5:22-23", "Ef 2:8-9", "He 11:1", "Stg 1:5", "1P 5:7",
        "1Jn 1:9", "Sal 37:4-5", "Lm 3:22-23", "Mi 6:8", "Mt 5:14-16", "Jn 14:6", "Jn 14:27",
        "Ro 5:8", "Ro 6:23", "Ro 10:9", "Ro 15:13", "2Co 5:17", "2Co 12:9", "Ef 3:20", "Ef 6:10-11",
        "Fil 4:6-7", "Col 3:23", "1Ts 5:16-18", "He 4:12", "He 12:1-2", "He 13:5", "Stg 1:2-3",
        "1P 2:9", "1Jn 4:7-8", "1Jn 4:18", "Ap 21:4", "Sal 1:1-3", "Sal 27:1", "Sal 34:8",
        "Sal 51:10", "Sal 91:1-2", "Sal 100:4-5", "Sal 103:2-4", "Sal 121:1-2", "Sal 139:14",
        "Sal 145:18", "Pr 16:3", "Pr 18:10", "Pr 22:6", "Ec 3:1", "Is 26:3", "Is 43:2", "Is 53:5",
        "Is 55:8-9", "Jer 33:3", "Sof 3:17", "Nah 1:7", "Hab 3:19", "Mt 5:3-6", "Mt 7:7", "Mt 22:37-39",
        "Mt 28:19-20", "Mr 10:27", "Lc 1:37", "Lc 6:31", "Jn 1:1", "Jn 1:12", "Jn 8:12", "Jn 8:32",
        "Jn 10:10", "Jn 11:25", "Jn 13:34-35", "Jn 15:5", "Jn 16:33", "Hch 1:8", "Hch 4:12",
        "Ro 1:16", "Ro 8:1", "Ro 8:38-39", "Ro 12:12", "1Co 10:13", "1Co 15:58", "2Co 4:16-18",
        "Gá 2:20", "Gá 6:9", "Ef 4:32", "Fil 1:6", "Fil 2:3-4", "Fil 3:13-14", "Col 3:2",
        "2Ti 3:16-17", "Tit 2:11", "He 10:23", "Stg 4:8", "1P 1:3", "2P 3:9", "1Jn 5:14", "Ap 3:20",
        "Dt 31:6", "Nm 6:24-26", "1S 16:7", "1Cr 16:34", "2Cr 7:14", "Neh 8:10", "Job 19:25",
        "Sal 4:8", "Sal 16:11", "Sal 19:14", "Sal 32:8", "Sal 55:22", "Sal 62:1-2", "Sal 84:11",
        "Sal 118:24", "Sal 133:1", "Is 9:6", "Is 12:2", "Is 30:15", "Is 54:10", "Ez 36:26",
        "Mal 3:10", "Mt 6:34", "Mt 18:20", "Lc 12:32", "Jn 6:35", "Jn 20:29", "Ro 3:23-24",
        "1Co 2:9", "1Co 16:14", "Ef 5:1-2", "Col 2:6-7", "1Ts 4:16-17", "He 4:16", "Stg 5:16",
        "1P 3:15", "1Jn 3:1", "Jud 1:24-25", "Ap 22:20",
    )

    fun hoy(fecha: LocalDate = LocalDate.now()): Referencia {
        val i = Math.floorMod(fecha.toEpochDay(), lista.size.toLong()).toInt()
        return Libros.leerReferencia(lista[i]) ?: Referencia(43, 3, 16)
    }
}
