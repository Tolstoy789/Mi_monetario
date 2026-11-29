package cl.clpconversor.domain.model

/** Apariencia elegida por el usuario. Por defecto la app abre en modo oscuro. */
enum class ThemeMode(val label: String) {
    DARK("Oscuro"),
    LIGHT("Claro"),
    SYSTEM("Según el sistema"),
}
