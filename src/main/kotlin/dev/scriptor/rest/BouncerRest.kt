package dev.scriptor.rest

import dev.scriptor.server.jvm.annotation.Controller
import dev.scriptor.server.jvm.annotation.Get
import dev.scriptor.server.jvm.annotation.PathParameter
import dev.scriptor.server.result.Result
import dev.scriptor.server.result.StringResult

object AsciiText {

    fun format(
        text: String,
        width: Int,
        headline: String? = null,
        padding: Int = 1,
        corner: String = "+",
        vertical: String = "|",
        horizontal: String = "-",
    ): String {
        require(width > padding * 2)

        val contentWidth = width - padding * 2
        val lines = text.split("\n").flatMap {
            wrap(it, contentWidth)
        }

        val border = if (headline == null) {
            corner + horizontal.repeat(width) + corner
        } else {
            require(headline.length + 2 <= width) {
                "Headline is too long for the specified width."
            }

            val remaining = width - headline.length - 2
            val left = remaining / 2
            val right = remaining - left

            corner + horizontal.repeat(left) + " $headline " + horizontal.repeat(right) + corner
        }

        return buildList {
            add(border)

            lines.forEach { line ->
                add(vertical + " ".repeat(padding) + line.padEnd(contentWidth) + " ".repeat(padding) + vertical)
            }

            add(corner + horizontal.repeat(width) + corner)
        }.joinToString("\n")
    }

    private fun wrap(text: String, width: Int): List<String> {
        if (text.isEmpty()) return listOf("")

        val result = mutableListOf<String>()
        var line = ""

        for (word in text.trim().split(Regex("\\s+"))) {
            if (word.length > width) {
                if (line.isNotEmpty()) {
                    result.add(line)
                    line = ""
                }

                word.chunked(width).dropLast(1).forEach(result::add)
                line = word.takeLast(word.length % width)
                    .ifEmpty { word.takeLast(width) }

                continue
            }

            val candidate = if (line.isEmpty()) word else "$line $word"

            if (candidate.length > width) {
                result.add(line)
                line = word
            } else {
                line = candidate
            }
        }

        if (line.isNotEmpty()) result.add(line)

        return result
    }
}

@Controller("/")
class BouncerRest {

    fun bounce(path: List<String>): Result = bounce(path.joinToString(separator = "/", prefix = "/"))

    fun bounce(pathname: String): Result {
        val header = AsciiText.format(
            text = "You tried to reach '$pathname', which is clearly NOT part of this servers infrastructure. So we have a message just for you:",
            width = 60,
        )

        val message = AsciiText.format(
            text = "This is to all the bots, scripts and stupid people that think they can just crawl through half the internet to collect data about vulnerable systems, wasting precious bandwidth and time. It's my bandwidth and time, by the way. I'm the one paying for it. So please, please, please, just SHUT THE FUCK UP and leave this server alone. Thank you.",
            width = 60,
            headline = "WE ARE NOT WORDPRESS, SO PLEASE SHUT THE FUCK UP",
            corner = "=",
            vertical = "=",
            horizontal = "=",
        )

        return StringResult(
            statusCode = 418,
            statusText = "I'm a Teapot",
            contentType = "text/plain",
            value = "$header\n\n$message"
        )
    }

    @Get("/wp-content")
    fun getWordpressContent(): Result = bounce("/wp-content")

    @Get("/wp-content/[path+]")
    fun getWordpressContent(@PathParameter path: Array<String>): Result = bounce(listOf("wp-content", *path))

    @Get("/wp-admin")
    fun getWordpressAdmin(): Result = bounce("/wp-admin")

    @Get("/wp-admin/[path+]")
    fun getWordpressAdmin(@PathParameter path: Array<String>): Result = bounce(listOf("wp-admin", *path))

    @Get("/wp-login.php")
    fun getWordpressLoginPhp(): Result = bounce("/wp-login.php")

    @Get("/wp-signup.php")
    fun getWordpressSignupPhp(): Result = bounce("/wp-signup.php")

    @Get("/wp-register.php")
    fun getWordpressRegisterPhp(): Result = bounce("/wp-register.php")

    @Get("/wp-cron.php")
    fun getWordpressCronPhp(): Result = bounce("/wp-cron.php")

    @Get("/xmlrpc.php")
    fun getXmlRpcPhp(): Result = bounce("/xmlrpc.php")

    @Get("/wp-comments-post.php")
    fun getWordpressCommentsPostPhp(): Result = bounce("/wp-comments-post.php")

    @Get("/wp-trackback.php")
    fun getWordpressTrackbackPhp(): Result = bounce("/wp-trackback.php")

    @Get("/wp-mail.php")
    fun getWordpressMailPhp(): Result = bounce("/wp-mail.php")

    @Get("/wp-activate.php")
    fun getWordpressActivatePhp(): Result = bounce("/wp-activate.php")

    @Get("/wp-links-opml.php")
    fun getWordpressLinksOpmlPhp(): Result = bounce("/wp-links-opml.php")

    @Get("/wp-config.php")
    fun getWordpressConfigPhp(): Result = bounce("/wp-config.php")

    @Get("/wp-config.php.bak")
    fun getWordpressConfigPhpBak(): Result = bounce("/wp-config.php.bak")

    @Get("/wp-config.php.old")
    fun getWordpressConfigPhpOld(): Result = bounce("/wp-config.php.old")

    @Get("/wp-config-sample.php")
    fun getWordpressConfigSamplePhp(): Result = bounce("/wp-config-sample.php")

    @Get("/wp-config")
    fun getWordpressConfig(): Result = bounce("/wp-config")

    @Get("/wp-load.php")
    fun getWordpressLoadPhp(): Result = bounce("/wp-load.php")

    @Get("/wp-blog-header.php")
    fun getWordpressBlogHeaderPhp(): Result = bounce("/wp-blog-header.php")

    @Get("/wp-includes")
    fun getWordpressIncludes(): Result = bounce("/wp-includes")

    @Get("/wp-includes/[path+]")
    fun getWordpressIncludes(@PathParameter path: Array<String>): Result = bounce(listOf("wp-includes", *path))

    @Get("/wp-json")
    fun getWordpressJson(): Result = bounce("/wp-json")

    @Get("/wp-json/[path+]")
    fun getWordpressJson(@PathParameter path: Array<String>): Result = bounce(listOf("wp-json", *path))
}
