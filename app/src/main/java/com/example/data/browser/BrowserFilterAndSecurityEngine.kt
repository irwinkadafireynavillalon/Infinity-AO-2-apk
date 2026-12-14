package com.example.data.browser

import android.net.Uri
import com.example.data.local.BrowserBookmarkEntity
import com.example.domain.model.BrowserAdBlockLevel
import com.example.domain.model.BrowserSearchEngine
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.UUID

data class FilterMatchResult(
    val blocked: Boolean,
    val category: String = "Permitido",
    val matchedRule: String = ""
)

object BrowserFilterAndSecurityEngine {

    private val standardAdDomains = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
        "ads.yahoo.com", "adnxs.com", "taboola.com", "outbrain.com", "pubmatic.com",
        "rubiconproject.com", "openx.net", "criteo.com", "adsafeprotected.com",
        "moatads.com", "amazon-adsystem.com", "admob.com", "unityads.unity3d.com",
        "applovin.com", "ironsrc.com", "media.net", "revcontent.com", "mgid.com"
    )

    private val trackerDomains = setOf(
        "google-analytics.com", "googletagmanager.com", "connect.facebook.net",
        "analytics.twitter.com", "pixel.facebook.com", "hotjar.com", "mixpanel.com",
        "segment.io", "amplitude.com", "clarity.ms", "scorecardresearch.com",
        "quantserve.com", "chartbeat.com", "branch.io", "appsflyer.com", "adjust.com",
        "sentry.io", "bugsnag.com", "newrelic.com"
    )

    private val threatCryptoDomains = setOf(
        "coinhive.com", "coin-hive.com", "jsecoin.com", "cryptoloot.pro",
        "minero.cc", "webminepool.com", "authedmine.com", "phishing-verify-login.example",
        "malware-drop.example"
    )

    private val trackingParams = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "fbclid", "gclid", "dclid", "msclkid", "mc_cid", "mc_eid", "igshid", "si", "_hsenc", "_hsmi"
    )

    fun evaluateRequest(
        requestUrl: String,
        pageHost: String,
        level: BrowserAdBlockLevel,
        customRulesRaw: String,
        whitelistRaw: String
    ): FilterMatchResult {
        if (level == BrowserAdBlockLevel.OFF) return FilterMatchResult(false)
        val uri = runCatching { Uri.parse(requestUrl) }.getOrNull() ?: return FilterMatchResult(false)
        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return FilterMatchResult(false)

        val whitelisted = whitelistRaw.lines()
            .flatMap { it.split(",") }
            .map { it.trim().lowercase().removePrefix("www.") }
            .filter { it.isNotBlank() }
        if (whitelisted.any { pageHost.equals(it, true) || pageHost.endsWith(".$it") || host == it }) {
            return FilterMatchResult(false, "Lista blanca")
        }

        if (threatCryptoDomains.any { host == it || host.endsWith(".$it") }) {
            return FilterMatchResult(true, "Amenaza / Minería", host)
        }
        if (standardAdDomains.any { host == it || host.endsWith(".$it") }) {
            return FilterMatchResult(true, "Anuncio", host)
        }
        if (level == BrowserAdBlockLevel.STRICT && trackerDomains.any { host == it || host.endsWith(".$it") }) {
            return FilterMatchResult(true, "Rastreador", host)
        }
        if (level == BrowserAdBlockLevel.STRICT) {
            val lowerPath = uri.encodedPath?.lowercase().orEmpty()
            if (lowerPath.contains("/ads/") || lowerPath.contains("/adserver") || lowerPath.contains("pixel.gif")) {
                return FilterMatchResult(true, "Heurística Estricta", lowerPath)
            }
        }

        val customRules = customRulesRaw.lines().map { it.trim().lowercase() }.filter { it.isNotBlank() && !it.startsWith("!") }
        for (rule in customRules) {
            val clean = rule.removePrefix("||").removeSuffix("^").trim()
            if (clean.isNotBlank() && requestUrl.lowercase().contains(clean)) {
                return FilterMatchResult(true, "Regla personalizada", rule)
            }
        }
        return FilterMatchResult(false)
    }

    fun sanitizeAndUpgradeUrl(
        rawUrl: String,
        httpsOnly: Boolean
    ): String {
        var working = rawUrl.trim()
        if (working.startsWith("about:") || working.startsWith("javascript:") || working.startsWith("data:") || working.startsWith("file:")) {
            return working
        }
        if (httpsOnly && working.startsWith("http://", ignoreCase = true)) {
            working = "https://" + working.substring(7)
        }
        return runCatching {
            val uri = Uri.parse(working)
            if (uri.queryParameterNames.none { it.lowercase() in trackingParams }) {
                working
            } else {
                val builder = uri.buildUpon().clearQuery()
                for (name in uri.queryParameterNames) {
                    if (name.lowercase() !in trackingParams) {
                        uri.getQueryParameters(name).forEach { v -> builder.appendQueryParameter(name, v) }
                    }
                }
                builder.build().toString()
            }
        }.getOrDefault(working)
    }

    fun resolveOmniboxInput(
        input: String,
        engine: BrowserSearchEngine,
        customSearchUrl: String,
        httpsOnly: Boolean
    ): String {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return "about:blank"
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) ||
            trimmed.startsWith("about:") || trimmed.startsWith("file:")
        ) {
            return sanitizeAndUpgradeUrl(trimmed, httpsOnly)
        }
        val looksLikeDomain = !trimmed.contains(" ") && trimmed.contains(".") && !trimmed.endsWith(".")
        if (looksLikeDomain) {
            val scheme = if (httpsOnly) "https://" else "https://"
            return sanitizeAndUpgradeUrl("$scheme$trimmed", httpsOnly)
        }
        val encoded = runCatching { URLEncoder.encode(trimmed, "UTF-8") }.getOrDefault(trimmed.replace(" ", "+"))
        val template = if (engine == BrowserSearchEngine.CUSTOM && customSearchUrl.contains("%s")) {
            customSearchUrl
        } else {
            engine.searchUrlTemplate
        }
        return template.replace("%s", encoded)
    }

    fun isExternalAppScheme(url: String): Boolean {
        val lower = url.lowercase()
        return lower.startsWith("intent:") || lower.startsWith("market:") ||
            lower.startsWith("tel:") || lower.startsWith("mailto:") || lower.startsWith("whatsapp:")
    }

    fun antiFingerprintJs(): String = """
        (function(){
          try {
            if (window.__infAntiFp) return;
            window.__infAntiFp = true;
            Object.defineProperty(navigator, 'webdriver', { get: () => false });
            Object.defineProperty(navigator, 'deviceMemory', { get: () => 8 });
            Object.defineProperty(navigator, 'hardwareConcurrency', { get: () => 8 });
            if (window.RTCPeerConnection) {
              window.RTCPeerConnection = function() { throw new Error('WebRTC bloqueado por escudo Infinity'); };
            }
            const origToDataURL = HTMLCanvasElement.prototype.toDataURL;
            HTMLCanvasElement.prototype.toDataURL = function() {
              try {
                const ctx = this.getContext('2d');
                if (ctx && this.width > 0 && this.height > 0) {
                  ctx.fillStyle = 'rgba(1,1,1,0.01)';
                  ctx.fillRect(0, 0, 1, 1);
                }
              } catch(e) {}
              return origToDataURL.apply(this, arguments);
            };
          } catch(e) {}
        })();
    """.trimIndent()

    fun darkReaderCssJs(enabled: Boolean): String = if (!enabled) {
        "(function(){ const el=document.getElementById('__inf_dark_reader'); if(el) el.remove(); })();"
    } else {
        """
        (function(){
          let style = document.getElementById('__inf_dark_reader');
          if(!style){
            style = document.createElement('style');
            style.id = '__inf_dark_reader';
            style.textContent = 'html { filter: invert(0.92) hue-rotate(180deg) !important; background: #0C0910 !important; } img, video, picture, canvas, svg { filter: invert(1) hue-rotate(180deg) !important; }';
            (document.head || document.documentElement).appendChild(style);
          }
        })();
        """.trimIndent()
    }

    fun readerModeJs(enabled: Boolean, themeMode: String = "OLED"): String {
        if (!enabled) return "location.reload();"
        val (bg, fg) = when (themeMode) {
            "SEPIA" -> "#F4ECD8" to "#3D2B1F"
            "PAPEL" -> "#FAFAFA" to "#18181B"
            else -> "#0C0910" to "#F5F2FA"
        }
        return """
        (function(){
          const title = document.title || 'Modo Lectura';
          const nodes = Array.from(document.querySelectorAll('article p, main p, p, h1, h2, h3, li'));
          const textHtml = nodes.filter(n => (n.innerText || '').trim().length > 25)
            .map(n => '<' + n.tagName.toLowerCase() + '>' + n.innerText.replace(/</g,'&lt;') + '</' + n.tagName.toLowerCase() + '>')
            .join('');
          document.body.innerHTML = '<div style="max-width:740px;margin:0 auto;padding:24px;font-family:sans-serif;line-height:1.7;background:$bg;color:$fg;">'
            + '<h1 style="color:#FFD400;margin-bottom:16px;">' + title + '</h1>'
            + (textHtml || '<p>No se detectó artículo principal en esta página.</p>')
            + '</div>';
          document.body.style.background = '$bg';
          document.body.style.color = '$fg';
        })();
        """.trimIndent()
    }

    fun elementPickerJs(): String = """
        (function(){
          if(window.__infPickerOn) { window.__infPickerOn = false; return 'Selector desactivado'; }
          window.__infPickerOn = true;
          const handler = function(e){
            if(!window.__infPickerOn) return;
            e.preventDefault(); e.stopPropagation();
            e.target.style.display = 'none';
            window.__infPickerOn = false;
            document.removeEventListener('click', handler, true);
          };
          document.addEventListener('click', handler, true);
          return 'Toca cualquier banner o elemento de la página para ocultarlo';
        })();
    """.trimIndent()

    fun exportBookmarksAsNetscapeHtml(bookmarks: List<BrowserBookmarkEntity>): String = buildString {
        appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
        appendLine("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">")
        appendLine("<TITLE>Infinity Marcadores</TITLE>")
        appendLine("<H1>Marcadores Infinity</H1>")
        appendLine("<DL><p>")
        bookmarks.groupBy { it.folderName.ifBlank { "Marcadores" } }.forEach { (folder, items) ->
            appendLine("  <DT><H3>$folder</H3>")
            appendLine("  <DL><p>")
            items.forEach { b ->
                appendLine("    <DT><A HREF=\"${b.url}\">${b.title}</A>")
            }
            appendLine("  </DL><p>")
        }
        appendLine("</DL><p>")
    }

    fun parseBookmarksFromText(raw: String): List<BrowserBookmarkEntity> {
        val now = System.currentTimeMillis()
        val trimmed = raw.trim()
        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            return runCatching {
                val arr = if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed).getJSONArray("bookmarks")
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val url = obj.optString("url")
                        if (url.isNotBlank()) {
                            add(
                                BrowserBookmarkEntity(
                                    id = UUID.randomUUID().toString(),
                                    title = obj.optString("title", url),
                                    url = url,
                                    folderName = obj.optString("folder", "Importados"),
                                    tagsCsv = obj.optString("tags", ""),
                                    createdAt = now
                                )
                            )
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }
        val regex = Regex("<A[^>]+HREF=\"([^\"]+)\"[^>]*>(.*?)</A>", RegexOption.IGNORE_CASE)
        return regex.findAll(raw).map { match ->
            val url = match.groupValues[1]
            val title = match.groupValues[2].ifBlank { url }
            BrowserBookmarkEntity(
                id = UUID.randomUUID().toString(),
                title = title,
                url = url,
                folderName = "Importados HTML",
                tagsCsv = "",
                createdAt = now
            )
        }.toList()
    }
}
