package com.tunturo.app.map

import java.io.File

/**
 * Les drapeaux des cartes nationales : ceux livres avec l'application (assets/flags), et ceux qu'une
 * carte importee d'un nouveau pays fait telecharger depuis flag-icons (lipis/flag-icons, licence MIT,
 * la meme collection que les drapeaux livres, au format carre 1x1).
 *
 * **Telecharge une fois, garde sur le telephone.** Le drapeau sert hors ligne comme le reste de
 * l'interface ; il est donc ecrit dans le dossier prive de l'application, et non laisse au cache de
 * Coil qui peut l'evincer. Une absence de reseau a l'import n'est pas definitive : [missingCodes] est
 * relu au demarrage, et le telechargement retente.
 *
 * **Ce qui est accepte du reseau.** Un code de la forme de ceux de flag-icons (`fr`, `es-ct`, `gb-eng`),
 * jamais un chemin : il entre dans une URL et dans un nom de fichier. Et un corps qui est bien un SVG,
 * de taille raisonnable : une page d'erreur ou une reponse demesuree ne s'ecrit pas.
 */
object FlagStore {

    /** Ou flag-icons publie ses drapeaux carres. */
    const val SOURCE_URL_TEMPLATE = "https://raw.githubusercontent.com/lipis/flag-icons/main/flags/1x1/%s.svg"

    /** Les drapeaux de flag-icons pesent quelques kilo-octets ; au-dela, ce n'en est pas un. */
    const val MAX_SVG_BYTES = 200_000

    private val CODE_PATTERN = Regex("^[a-z]{2}(-[a-z]{2,3})?$")

    @Volatile private var bundledCodes: Set<String> = emptySet()
    @Volatile private var downloadDirectory: File? = null

    /**
     * @param bundled les codes des drapeaux livres (noms des fichiers de assets/flags, sans extension).
     * @param directory le dossier ou ranger les drapeaux telecharges.
     */
    fun init(bundled: Set<String>, directory: File) {
        bundledCodes = bundled
        downloadDirectory = directory
    }

    /** Le code a-t-il la forme de ceux de flag-icons ? */
    fun isValidCode(code: String): Boolean = CODE_PATTERN.matches(code)

    /** Le code tel qu'il est range : en minuscules, sans blancs, ou null s'il n'est pas valable. */
    fun normalize(code: String?): String? =
        code?.trim()?.lowercase()?.takeIf { isValidCode(it) }

    /** Le fichier d'un drapeau telecharge (qu'il existe ou non), ou null avant [init]. */
    fun downloadedFile(code: String): File? = downloadDirectory?.let { File(it, "$code.svg") }

    /**
     * Le modele Coil du drapeau : l'asset s'il est livre, sinon le fichier telecharge. Un drapeau ni livre
     * ni encore telecharge pointe vers l'asset, qui n'existe pas : Coil n'affiche rien, la pastille reste
     * blanche, comme pour un drapeau livre qu'on n'aurait pas pu lire.
     */
    fun model(code: String): String {
        val file = downloadedFile(code)
        return if (code !in bundledCodes && file != null && file.exists()) "file://${file.absolutePath}"
        else flagAssetModel(code)
    }

    /** Les codes de [codes] qui ne sont ni livres ni deja telecharges, et qui meritent une requete. */
    fun missingCodes(codes: Collection<String>): List<String> =
        codes.distinct().filter { isValidCode(it) && it !in bundledCodes && downloadedFile(it)?.exists() == false }

    /** Le corps recu est-il un drapeau a garder ? Un SVG, ni vide ni demesure. */
    fun isPlausibleSvg(body: ByteArray?): Boolean {
        if (body == null || body.isEmpty() || body.size > MAX_SVG_BYTES) return false
        val head = body.copyOfRange(0, minOf(body.size, 512)).decodeToString()
        return head.contains("<svg")
    }

    /**
     * Telecharge les drapeaux manquants parmi [codes]. Un echec (reseau, 404 d'un code que flag-icons
     * n'a pas, corps douteux) laisse simplement le drapeau absent.
     *
     * @param fetch renvoie le corps de l'URL, ou null en cas d'echec (cf. TileHttp) ; en parametre pour
     *   les tests, qui n'ont pas de reseau.
     * @return les codes effectivement telecharges.
     */
    fun download(codes: Collection<String>, fetch: (String) -> ByteArray?): List<String> =
        missingCodes(codes).filter { code ->
            val target = downloadedFile(code) ?: return@filter false
            val body = runCatching { fetch(SOURCE_URL_TEMPLATE.format(code)) }.getOrNull()
            if (!isPlausibleSvg(body)) return@filter false
            runCatching {
                target.parentFile?.mkdirs()
                // Ecrit a cote puis renomme : un drapeau a moitie ecrit ne doit jamais passer pour present.
                val partial = File(target.parentFile, "${target.name}.part")
                partial.writeBytes(body!!)
                partial.renameTo(target)
            }.getOrDefault(false)
        }
}
