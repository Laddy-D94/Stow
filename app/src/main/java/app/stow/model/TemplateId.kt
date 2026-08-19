package app.stow.model

import kotlinx.serialization.Serializable

@Serializable
enum class TemplateId {
    GAMES, SOCIAL, PRODUCTIVITY, MAPS, NEWS, VIDEO, AUDIO, IMAGE,
    ACCESSIBILITY, MOST_USED, GOOGLE, FINANCE, OTHER
}
