/**
 * Minimaaliset selainglobaalit, jotta app-koodia (esim. i18n) voi importata node-ajossa.
 * Vitestin setupFiles alustaa nämä ennen testitiedostojen app-importteja.
 */
const g = global as { window?: unknown; document?: unknown }
g.window = g.window || { koskiLocalizationMap: {} }
g.document = g.document || { cookie: '' }

export {}
