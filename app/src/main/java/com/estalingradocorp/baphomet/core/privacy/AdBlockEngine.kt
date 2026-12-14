package com.estalingradocorp.baphomet.core.privacy

import java.net.URI

/**
 * Motor de bloqueo del Escudo Baphomet.
 *
 * Lista embebida de dominios de publicidad y rastreo (estilo EasyList/EasyPrivacy,
 * curada para máxima compatibilidad). Devuelve respuestas vacías con el MIME correcto
 * según el tipo de recurso, para bloquear anuncios y trackers sin romper el renderizado.
 */
object AdBlockEngine {

    enum class DomainType { AD, TRACKER }

    enum class ResourceKind { JS, CSS, IMAGE, FONT, MEDIA, HTML, OTHER }

    // -------------------------------------------------------------------
    //  Redes publicitarias y servidores de anuncios
    // -------------------------------------------------------------------
    private val adDomains = setOf(
        // Google / DoubleClick
        "doubleclick.net",
        "googlesyndication.com",
        "adservice.google.com",
        "googleadservices.com",
        "2mdn.net",
        "admob.com",
        // Amazon
        "amazon-adsystem.com",
        "a9.com",
        // Exchanges / SSP
        "adnxs.com",
        "appnexus.com",
        "adsrvr.org",
        "openx.net",
        "pubmatic.com",
        "smartadserver.com",
        "rubiconproject.com",
        "criteo.com",
        "criteo.net",
        "taboola.com",
        "taboolasyndication.com",
        "outbrain.com",
        "outbrainimg.com",
        "moatads.com",
        "mgid.com",
        "zedo.com",
        "casalemedia.com",
        "advertising.com",
        "adform.net",
        "adkernel.com",
        "adpushup.com",
        "adsterra.com",
        "adreactor.com",
        "exponential.com",
        "undertone.com",
        "teads.tv",
        "spotxchange.com",
        "spotx.tv",
        "immersiveads.com",
        "bannerflow.com",
        "cpx.to",
        "exoclick.com",
        "popads.net",
        "popunder.net",
        "propellerads.com",
        "trafficjunky.net",
        "trafficjunky.com",
        "fastclick.net",
        "adtech.de",
        "adtech.com",
        "atdmt.com",
        "invitemedia.com",
        "tacoda.net",
        "adbrite.com",
        "adengage.com",
        "admarketplace.net",
        "admeld.com",
        "adscale.de",
        "adsonar.com",
        "adsupply.com",
        "adtiger.de",
        "adwords.google.com",
        "bidvertiser.com",
        "clickability.com",
        "clickbooth.com",
        "cpmstar.com",
        "dmtry.com",
        "everesttech.net",
        "flashtalking.com",
        "imrworldwide.com",
        "interclick.com",
        "lifeinca.com",
        "mediaplex.com",
        "microad.jp",
        "murasu.com",
        "narrative.it",
        "netmng.com",
        "omgserving.com",
        "pointroll.com",
        "rightmedia.com",
        "servedbyadbutler.com",
        "serving-sys.com",
        "specificmedia.com",
        "specificclick.net",
        "sponsorpay.com",
        "tribalfusion.com",
        "valueclick.com",
        "valueclickmedia.com",
        "valueclick.net",
        "xaxis.com",
        "z5x.net",
        "zemanta.com",
        "exitmonitor.com",
        "exitjunction.com",
        "verdadigital.com",
        "yieldmanager.com",
        "quinstreet.com",
        "sharethrough.com",
        "plista.com",
        "revcontent.com",
        "skimlinks.com",
        "viglink.com",
        "lqcdn.com",
        "affilately.com",
        // Publicidad móvil / in-app
        "adcolony.com",
        "inmobi.com",
        "mopub.com",
        "unityads.unity3d.com",
        "applovin.com",
        "chartboost.com",
        "vungle.com",
        "tapjoy.com",
        "ironsrc.com",
        "smaato.com",
        "mobfox.com",
        "revmob.com",
        "fyber.com",
        "supersonicads.com",
        // Anuncios de redes sociales
        "ads.twitter.com",
        "static.ads-twitter.com",
        "analytics.twitter.com",
        "ads.pinterest.com",
        "ct.pinterest.com",
        "tr.snapchat.com",
        "ads.snapchat.com",
        "ads.tiktok.com",
        "analytics.tiktok.com",
        "tt.omkt.co",
        "ads.linkedin.com",
        // Verificación de anuncios
        "doubleverify.com",
        "integralads.com",
        "adsafeprotected.com",
        // Google/IMA, YouTube player-side
        "imasdk.googleapis.com",
        "pagead2.googlesyndication.com",
        "googleads.g.doubleclick.net",
        "googleads4.g.doubleclick.net",
        "ads.youtube.com",
        "youtube-ui.googleads.com",
        // Otros servidores de anuncios móviles frecuentes
        "appcloudbox.com",
        "admixer.net"
    )

    // -------------------------------------------------------------------
    //  Rastreadores, analítica y telemetría
    // -------------------------------------------------------------------
    private val trackerDomains = setOf(
        // Analítica web
        "google-analytics.com",
        "analytics.google.com",
        "googletagservices.com",
        "urchin.com",
        "statcounter.com",
        "clicky.com",
        "kissmetrics.com",
        "mixpanel.com",
        "api-mixpanel.com",
        "amplitude.com",
        "segment.com",
        "segment.io",
        "fullstory.com",
        "edge.fullstory.com",
        "hotjar.com",
        "smartlook.com",
        "mouseflow.com",
        "clarity.ms",
        "heap.io",
        "convert.com",
        "vwo.com",
        "quantserve.com",
        "scorecardresearch.com",
        "chartbeat.com",
        "parsely.com",
        "quantcast.com",
        "crazyegg.com",
        "luckyorange.com",
        "sessioncam.com",
        "dynatrace.com",
        "newrelic.com",
        "nr-data.net",
        "gemius.pl",
        "sitestat.com",
        "webtrekk.com",
        "webtrends.com",
        "webtrendslive.com",
        "evercookie.org",
        "w55c.net",
        // Píxeles sociales (SDK de rastreo)
        "connect.facebook.net",
        "pixel.facebook.com",
        "twemoji.maxcdn.com",
        "analytics.pinterest.com",
        "px.ads.linkedin.com",
        // Identidad / fingerprinting
        "tapad.com",
        "lotame.com",
        "bluekai.com",
        "neustar.biz",
        "nudatasecurity.com",
        "id5-sync.com",
        "mxpnl.com",
        "eyeota.net",
        "krxd.net",
        "onaudience.com",
        "peer39.com",
        // Atribución
        "adjust.com",
        "appsflyer.com",
        "kochava.com",
        "singular.net",
        // Microsoft
        "bat.bing.com",
        "telemetry.microsoft.com",
        "dc.services.visualstudio.com",
        // Otras redes de rastreo
        "mc.yandex.ru",
        "alexametrics.com",
        "avocet.io",
        "btrll.com",
        "cdn.betrad.com",
        "clickaider.com",
        "clicktale.com",
        "cdn.clicktale.net",
        "dstillery.com",
        "jivox.com",
        "scentai.com",
        "scoutanalytics.net",
        "shareaholic.com",
        "simpli.fi",
        "tradedoubler.com",
        "treasuredata.com",
        "usabilla.com",
        "yieldbird.com",
        "yieldmo.com",
        "yieldtraffic.com",
        "indexww.com",
        "everesttech.net"
    )

    /** Clasifica la URL; null si no es bloqueable. */
    fun classify(url: String): DomainType? {
        val host = try {
            URI(url).host?.lowercase() ?: return null
        } catch (e: Exception) {
            return null
        }
        return when {
            matches(host, adDomains) -> DomainType.AD
            matches(host, trackerDomains) -> DomainType.TRACKER
            else -> null
        }
    }

    fun isAd(url: String): Boolean = classify(url) == DomainType.AD

    /** Determina el tipo de recurso a partir de la URL para devolver un MIME correcto. */
    fun resourceKind(url: String): ResourceKind {
        val path = try {
            URI(url).path?.lowercase() ?: ""
        } catch (e: Exception) {
            ""
        }
        return when {
            path.endsWith(".js") || path.endsWith(".mjs") -> ResourceKind.JS
            path.endsWith(".css") -> ResourceKind.CSS
            path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg") ||
                path.endsWith(".gif") || path.endsWith(".webp") || path.endsWith(".svg") ||
                path.endsWith(".ico") || path.endsWith(".avif") || path.endsWith(".bmp") -> ResourceKind.IMAGE
            path.endsWith(".woff") || path.endsWith(".woff2") || path.endsWith(".ttf") ||
                path.endsWith(".otf") || path.endsWith(".eot") || path.endsWith(".sfnt") -> ResourceKind.FONT
            path.endsWith(".mp4") || path.endsWith(".webm") || path.endsWith(".mp3") ||
                path.endsWith(".ogg") || path.endsWith(".m4a") || path.endsWith(".aac") ||
                path.endsWith(".flac") || path.endsWith(".wav") || path.endsWith(".m3u8") ||
                path.endsWith(".m4v") -> ResourceKind.MEDIA
            path.isBlank() || path == "/" || path.endsWith(".html") || path.endsWith(".htm") -> ResourceKind.HTML
            else -> ResourceKind.OTHER
        }
    }

    /** Respuesta de bloqueo con el MIME adecuado para no romper el renderizado. */
    fun blockedResource(url: String): BlockedResource {
        return when (resourceKind(url)) {
            ResourceKind.JS -> BlockedResource("text/javascript", "UTF-8", ByteArray(0))
            ResourceKind.CSS -> BlockedResource("text/css", "UTF-8", ByteArray(0))
            ResourceKind.IMAGE -> BlockedResource("image/gif", null, TRANSPARENT_GIF)
            ResourceKind.FONT -> BlockedResource("font/woff2", null, ByteArray(0))
            ResourceKind.MEDIA -> BlockedResource("video/mp4", null, ByteArray(0))
            ResourceKind.HTML -> BlockedResource("text/html", "UTF-8", "<html></html>".toByteArray(Charsets.UTF_8))
            ResourceKind.OTHER -> BlockedResource("text/plain", "UTF-8", ByteArray(0))
        }
    }

    private fun matches(host: String, domains: Set<String>): Boolean {
        // O(cantidad de etiquetas DNS), no O(tamaño de toda la lista) por request.
        // Importante en WebView: esta función se ejecuta para cada subrecurso.
        var candidate = host
        while (true) {
            if (candidate in domains) return true
            val dot = candidate.indexOf('.')
            if (dot < 0 || dot == candidate.lastIndex) return false
            candidate = candidate.substring(dot + 1)
        }
    }

    /** GIF transparente 1x1 usado para bloquear imágenes sin error de decodificación. */
    private val TRANSPARENT_GIF: ByteArray = intArrayOf(
        0x47, 0x49, 0x46, 0x38, 0x39, 0x61, // GIF89a
        0x01, 0x00, 0x01, 0x00,             // 1x1 px
        0x80, 0x00, 0x00,                   // color table
        0x00, 0x00, 0x00, 0x00, 0x00, 0x00, // dest
        0x2c, 0x00, 0x00, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00,
        0x02, 0x02, 0x44, 0x01, 0x00, 0x3b
    ).map { it.toByte() }.toByteArray()

    /** Contenido bloqueado (MIME + body) listo para `WebResourceResponse`. */
    data class BlockedResource(
        val mimeType: String,
        val encoding: String?,
        val body: ByteArray
    )
}