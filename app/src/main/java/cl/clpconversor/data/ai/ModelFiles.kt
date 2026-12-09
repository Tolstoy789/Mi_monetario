package cl.clpconversor.data.ai

import android.content.Context
import java.io.File

/**
 * Dónde se guarda Gemma 4 E2B. Va en noBackupFilesDir: Android nunca lo sube al respaldo
 * de Google (pesa 2,6 GB) y se borra al desinstalar la app.
 */
object ModelFiles {
    const val FILE_NAME = "gemma-4-E2B-it.litertlm"

    /** Modelo oficial de Google en Hugging Face (licencia Apache 2.0, sin registro). */
    const val DOWNLOAD_URL =
        "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/$FILE_NAME"

    /** Tamaño publicado (≈ 2.583 MB). Se usa para mostrar el progreso antes de conocer el real. */
    const val EXPECTED_BYTES = 2_583_000_000L

    /** Un archivo más chico que esto es una descarga incompleta o un error del servidor. */
    const val MIN_VALID_BYTES = 2_000_000_000L

    /** Espacio libre que se exige antes de descargar (modelo + caché del motor). */
    const val REQUIRED_FREE_BYTES = 3_300_000_000L

    fun dir(context: Context): File = File(context.noBackupFilesDir, "models").apply { mkdirs() }
    fun model(context: Context): File = File(dir(context), FILE_NAME)
    fun partial(context: Context): File = File(dir(context), "$FILE_NAME.part")
    fun cacheDir(context: Context): File = File(context.cacheDir, "litertlm").apply { mkdirs() }

    fun isReady(context: Context): Boolean = model(context).let { it.isFile && it.length() >= MIN_VALID_BYTES }
}
