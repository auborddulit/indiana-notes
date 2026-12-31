package io.github.auborddulit.indiananotes.sync

/**
 * La plus haute version « 1.x » de l'API Notes dans une liste comme [« 0.2 », « 1.3 »], ou null s'il
 * n'y en a pas : l'app Notes du serveur est alors trop ancienne. La protection contre les changements
 * des deux côtés demande au moins « 1.2 ».
 */
fun plusHauteVersion1(versions: List<String>): String? = versions
    .mapNotNull { v ->
        val morceaux = v.trim().split('.')
        val majeure = morceaux.getOrNull(0)?.toIntOrNull()
        val mineure = morceaux.getOrNull(1)?.toIntOrNull() ?: 0
        if (majeure == 1) mineure else null
    }
    .maxOrNull()?.let { "1.$it" }
