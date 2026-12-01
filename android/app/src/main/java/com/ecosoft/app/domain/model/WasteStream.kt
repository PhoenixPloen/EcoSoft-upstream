package com.ecosoft.app.domain.model

/**
 * Normative waste streams (NTP 900.058:2019). Single source of truth for the
 * catalogue, report detail and filters. The operational category is a separate
 * axis owned by the server; this enum must not be used as a priority engine.
 */
enum class WasteStream(
    val label: String,
    val colorToken: String,
    val examples: List<String>,
    val contentDescription: String,
) {
    APROVECHABLE(
        label = "Aprovechables",
        colorToken = "stream-green",
        examples = listOf(
            "Papel y cartón",
            "Vidrio",
            "Plástico",
            "Textiles",
            "Madera y cuero",
            "Metales y latas",
        ),
        contentDescription = "Corriente aprovechables, color verde",
    ),
    NO_APROVECHABLE(
        label = "No aprovechables",
        colorToken = "stream-black",
        examples = listOf(
            "Papel encerado o metalizado",
            "Cerámicos",
            "Colillas",
            "Pañales y residuos sanitarios",
        ),
        contentDescription = "Corriente no aprovechables, color negro",
    ),
    ORGANICO(
        label = "Orgánicos",
        colorToken = "stream-brown",
        examples = listOf(
            "Restos de alimentos",
            "Poda",
            "Hojarasca",
        ),
        contentDescription = "Corriente orgánicos, color marrón",
    ),
    PELIGROSO(
        label = "Peligrosos",
        colorToken = "stream-red",
        examples = listOf(
            "Pilas y baterías",
            "Lámparas",
            "Medicinas vencidas",
            "Envases de plaguicidas",
        ),
        contentDescription = "Corriente peligrosos, color rojo",
    ),
    ESPECIAL(
        label = "Manejo especial",
        colorToken = "stream-special",
        examples = listOf(
            "Residuos de construcción y demolición (RCD)",
            "Voluminosos",
            "RAEE",
        ),
        contentDescription = "Corriente de manejo especial, sin color normativo",
    ),
}
