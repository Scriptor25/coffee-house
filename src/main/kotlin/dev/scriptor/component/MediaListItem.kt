package dev.scriptor.component

import dev.scriptor.ui.Bundle
import dev.scriptor.ui.html.builder.HtmlGenericBuilder

data class MediaListItem(
    val href: String,
    val title: String,
    val description: String? = null,
    val thumbnail: (context(Bundle) HtmlGenericBuilder.(htmlClass: String?, sizes: String?) -> Unit) = { htmlClass, _ ->
        div({ this.htmlClass = htmlClass }) {}
    },
)
