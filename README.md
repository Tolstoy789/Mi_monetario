# CLP Conversor

App Android personal para convertir montos a pesos chilenos (UF, UTM, IVP, divisas, metales y cripto),
con widget, indicadores económicos, alertas de precio y calculadoras chilenas.
Kotlin + Jetpack Compose (Material 3) + Clean Architecture/MVVM + Hilt + Room + WorkManager + Glance.

## Cómo instalarla

### Opción A: APK desde GitHub (sin Android Studio)

1. El proyecto vive en un repositorio privado `clp-conversor`. Cada cambio en `main` compila la app
   en GitHub Actions y publica el APK en **Releases**.
2. Desde el teléfono abre `https://github.com/<tu-usuario>/clp-conversor/releases/latest`
   (con tu sesión de GitHub iniciada) y descarga `clp-conversor-N.apk`.
3. Ábrelo e instálalo. Android pedirá permitir apps de esa fuente (el navegador o "Archivos").
4. Las versiones siguientes se instalan encima y conservan tus datos.

El workflow está en `.github/workflows/android.yml`. Si una compilación falla, en la pestaña
**Actions** queda el error y un artefacto `reportes-N` con el detalle.

### Opción B: Android Studio

1. Android Studio 2025.1 "Narwhal" o más nuevo.
2. **File > Open** sobre la carpeta `clp-conversor` y espera el "Gradle Sync".
3. Conecta el teléfono (depuración USB) y presiona **Run ▶**.

### Firma

`app/debug.keystore` es una clave de prueba (contraseña pública `android`) incluida a propósito:
así el APK de GitHub y el de Android Studio tienen la misma firma y se instalan uno encima del otro.
Sirve sólo para uso personal; no sirve para publicar en Play Store.

## Qué hace

### Conversor
- Conversión en ambos sentidos con teclado propio, chips de monedas favoritas (se eligen en Ajustes).
- **Ver en todas**: el monto en todas las monedas a la vez; tocar una la deja como destino.
- **Compartir** el resultado como texto y **Copiar**.
- Recuerda la última conversión al volver a abrir la app.

### Indicadores
- UF, UTM, IVP, dólar observado, euro, 9 divisas más (ARS, BRL, PEN, BOB, MXN, COP, GBP, CNY, JPY),
  oro y plata (onza y gramo), libra de cobre, bitcoin y USDT.
- Sección **Economía**: IPC, TPM, Imacec y desempleo, con su valor anterior y mini gráfico.
- Detalle con gráfico interactivo de **7 días, 30 días, 90 días y 1 año**. El historial de un año se
  descarga en segundo plano la primera vez (una vez al día como máximo).
- Campana en el detalle para crear una alerta de ese valor.

### Herramientas
- **Boleta de honorarios** (retención 15,25 % en 2026, 17 % desde 2028) e **IVA** 19 %.
- **Sueldo líquido**: AFP con su comisión, Fonasa o Isapre (plan en UF), contrato indefinido o a
  plazo fijo, topes imponibles e impuesto único. También calcula el bruto para un líquido deseado.
- **Reajuste UF**: cuánto vale hoy un monto de una fecha pasada, o el valor en pesos de un monto en UF
  en cualquier fecha desde 1990.
- **UF próxima**: la UF publicada hasta el día 9 del mes siguiente y, más allá, una estimación con el
  último IPC (marcada como "estimado").

### Alertas de precio
- "Sube de", "Baja de" o "Varía más de X % en el día", para cualquier instrumento.
- Se revisan en cada actualización (también en segundo plano) y avisan con una notificación.
  Las de umbral avisan una vez y se rearman cuando el valor vuelve al otro lado; las de variación,
  una vez por día. Android 13+ pide permiso de notificaciones al crear la primera.

### Widget
- Mantén presionada la pantalla de inicio > Widgets > CLP Conversor, o en la app:
  **Ajustes > Widget > Agregar a la pantalla de inicio**.
- Cada widget muestra **hasta 6 valores** en el orden que elijas. Para cambiarlos toca el ícono de
  ajustes del widget o mantenlo presionado y elige configurar.
- Se adapta al tamaño: con 1 fila de alto muestra los valores lado a lado; con más alto, una lista
  con tantas filas como quepan (agrándalo si elegiste 6).
- Sigue el tema de la app (oscuro, claro o según el sistema). Tocar un valor abre el conversor con
  ese valor; ⟳ actualiza al tiro.

### Accesos rápidos
- Mantén presionado el ícono de la app: **Convertir dólares, Convertir UF, Boleta de honorarios y
  Sueldo líquido**.
- Botón **Dólar hoy** para la cortina de ajustes rápidos (edita la cortina y arrástralo). Muestra el
  dólar guardado y su variación; al tocarlo abre el conversor.

### Ajustes
- Tema, frecuencia de actualización en segundo plano (1, 3, 6 o 12 horas), "sólo con Wi-Fi",
  monedas favoritas, alertas, widget y versión.
- **Respaldo**: los ajustes, alertas, favoritos, perfil de sueldo e historial se incluyen en el
  respaldo automático de Android (cuenta de Google) y vuelven al restaurar en otro teléfono.

## Fuentes de datos

| Valores | Fuente | Respaldo |
|---|---|---|
| UF, UTM, IVP, dólar observado, euro, libra de cobre, IPC, TPM, Imacec, desempleo | mindicador.cl | findic.cl |
| ARS, BRL, PEN, BOB, MXN, COP, GBP, CNY, JPY | open.er-api.com (base USD, cruzado a CLP) | — |
| Oro y plata (USD/onza) | api.gold-api.com × dólar observado | — |
| Bitcoin y USDT | api.coingecko.com (directo en CLP) | — |

Si una fuente falla, las demás se guardan igual y se mantiene el último valor conocido.
Para divisas y metales la variación diaria se calcula con el historial que la app va guardando.

En GitHub, **Actions > Verificar fuentes de datos > Run workflow** consulta todas las APIs y muestra
cómo responden hoy (sirve para detectar si alguna cambió su formato).

## Parámetros de sueldo (revisar cada año)

Están en `domain/usecase/SalaryCalculator.kt`. Valores vigentes al 27-11-2026:

- Tope imponible AFP y salud: **90 UF**; seguro de cesantía: **135,2 UF** (desde febrero de 2026).
- Cotización AFP: 10 % + comisión. Comisiones: Capital 1,44 %, Cuprum 1,44 %, Habitat 1,27 %,
  Modelo 0,58 %, PlanVital 1,16 %, Provida 1,45 %, Uno 0,46 % (Superintendencia de Pensiones).
- Salud 7 % (con Isapre se paga el plan si es mayor, pero para el impuesto sólo se descuenta el 7 %).
- Seguro de cesantía del trabajador: 0,6 % indefinido, 0 % plazo fijo.
- Impuesto único mensual (tabla SII): tramos desde 13,5 / 30 / 50 / 70 / 90 / 120 / 310 UTM,
  tasas 4 / 8 / 13,5 / 23 / 30,4 / 35 / 40 %, rebajas 0,54 / 1,74 / 4,49 / 11,14 / 17,80 / 23,32 / 38,82 UTM.

El resultado es una estimación: no considera APV, cargas, horas extra ni otros descuentos voluntarios.

## Estructura

```
cl.clpconversor
├── ClpConversorApp.kt        Application con Hilt (canal de notificaciones y sincronización)
├── MainActivity.kt           Recibe los pedidos del widget, accesos directos y alertas
├── core/format/              Formato chileno ($ 41.371,05), fechas y lectura de montos
├── di/                       Módulos de Hilt (red, Room, DataStore, dispatchers)
├── domain/
│   ├── model/                Instrumentos, indicadores, alertas, ajustes, selección del widget
│   ├── repository/           Interfaz del repositorio
│   └── usecase/              Conversión, honorarios/IVA, sueldo, UF, alertas
├── data/
│   ├── remote/               Retrofit: mindicador.cl (respaldo findic.cl), open.er-api, gold-api, CoinGecko
│   ├── local/                Room: últimos valores, historial, indicadores y UF futura
│   ├── mapper/               Cálculos puros (cruces de divisas, series, variación)
│   ├── settings/             DataStore: ajustes, favoritos, perfil de sueldo y alertas
│   └── repository/           QuotesRepositoryImpl
├── workers/                  WorkManager + SyncCoordinator (widget, alertas, historial largo)
├── notifications/            Notificaciones de alertas
├── tile/                     Botón de la cortina de ajustes rápidos
├── widget/                   Widget (Glance) y su pantalla de configuración
└── ui/
    ├── common/               Estado compartido y pedidos de apertura
    ├── theme/                Sistema de diseño "Neo-Banca"
    ├── components/           Tarjetas, gráficos, recibo, editor de alertas, permisos
    ├── navigation/           3 pestañas + Ajustes
    ├── converter/            Conversor
    ├── indicators/           Indicadores, economía y detalle
    ├── tools/                Boleta, IVA, sueldo líquido, reajuste UF y UF próxima
    └── settings/             Ajustes
```

## Pruebas

`./gradlew testDebugUnitTest` (o clic derecho en `app/src/test` > Run Tests). Cubren el formato
chileno, los cruces de divisas, honorarios e IVA, sueldo líquido, UF, alertas y la selección del widget.

## Historial

- Paso 1: esqueleto, dependencias, navegación, tema y formato chileno.
- Paso 2: datos, caché offline, WorkManager y widget.
- Paso 3: conversor, dashboard, gráficos, ícono "Signo peso" y pantalla de inicio animada.
- Paso 4: boletas de honorarios e IVA; rediseño "Neo-Banca".
- Paso 5: compilación en GitHub, alertas, widget configurable, sueldo líquido, reajuste y UF próxima,
  ver en todas las monedas y compartir, IPC/TPM/Imacec/desempleo y 9 divisas, gráficos de 90 días
  y 1 año, Ajustes, accesos directos, botón de la cortina y respaldo.

Mockups del diseño: https://claude.ai/artifact/XTinun7xzfYfsmXx1Gdai4
Tipografía: Plus Jakarta Sans (SIL Open Font License 1.1), en `res/font/`.
