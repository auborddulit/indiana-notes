package io.github.auborddulit.indiananotes.systeme

import io.github.auborddulit.kit.nextcloud.Chiffre

/** Un faux chiffrement, réversible et reconnaissable : le vrai a besoin d'un téléphone. */
internal class ChiffreDEssai : Chiffre {
    override fun chiffrer(clair: String): String? = "chiffré:" + clair.reversed()
    override fun dechiffrer(chiffre: String): String? =
        if (!chiffre.startsWith("chiffré:")) null else chiffre.removePrefix("chiffré:").reversed()
}
