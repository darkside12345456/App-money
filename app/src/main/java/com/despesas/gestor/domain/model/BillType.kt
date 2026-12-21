package com.despesas.gestor.domain.model

import java.text.Normalizer

/**
 * As contas fixas habituais de uma casa. Cada uma aparece como um mosaico no
 * ecrã "Contas", onde basta tocar para registar o valor do mês.
 *
 * As contas são guardadas como despesas fixas com o [label] como nome; os
 * [aliases] permitem reconhecer nomes antigos/alternativos (ex.: "EDP" = Luz).
 */
enum class BillType(
    val id: String,
    val label: String,
    private val aliases: List<String>
) {
    AGUA("agua", "Água", listOf("agua", "aguas", "epal", "smas", "indaqua")),
    LUZ("luz", "Luz", listOf("luz", "eletricidade", "electricidade", "energia", "edp", "endesa", "iberdrola")),
    GAS("gas", "Gás", listOf("gas", "gas natural", "galp gas", "botija")),
    RENDA("renda", "Renda", listOf("renda", "aluguer", "prestacao", "prestacao casa", "credito habitacao", "hipoteca")),
    INTERNET("internet", "Internet", listOf("internet", "net", "fibra", "tv", "meo", "nos", "vodafone", "nowo", "digi")),
    TELEMOVEL("telemovel", "Telemóvel", listOf("telemovel", "telefone", "tlm", "movel", "rede movel")),
    STREAMING("streaming", "Streaming", listOf("streaming", "netflix", "spotify", "hbo", "max", "disney", "prime video", "youtube", "apple tv", "dazn"));

    /** Verdadeiro se o nome de uma despesa fixa corresponde a esta conta. */
    fun matches(name: String): Boolean {
        val n = normalize(name)
        if (n == normalize(label)) return true
        val words = n.split(' ', '-', '/', '+').filter { it.isNotBlank() }.toSet()
        return aliases.any { alias ->
            if (alias.contains(' ')) n.contains(alias) else alias in words
        }
    }

    companion object {
        /** A conta-tipo de uma despesa fixa, ou null se for uma "outra conta". */
        fun of(name: String): BillType? = entries.firstOrNull { it.matches(name) }

        fun normalize(text: String): String =
            Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
    }
}
