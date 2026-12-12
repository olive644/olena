package olenastudy.app.domain.agenda

/** O fuso da Agenda, como src/data/agenda-time-zone.ts: o da conta, senão o do aparelho, senão o de São Paulo. */
object AgendaZones {
    private val brazilian = setOf(
        "America/Sao_Paulo", "America/Bahia", "America/Fortaleza", "America/Recife", "America/Araguaina",
        "America/Maceio", "America/Belem", "America/Santarem", "America/Manaus", "America/Boa_Vista",
        "America/Porto_Velho", "America/Campo_Grande", "America/Cuiaba", "America/Rio_Branco",
        "America/Eirunepe", "America/Noronha",
    )

    fun resolve(account: String?, device: String): String =
        if (account != null && account in brazilian) account else if (device in brazilian) device else "America/Sao_Paulo"
}
