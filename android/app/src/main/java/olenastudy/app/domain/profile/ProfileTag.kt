package olenastudy.app.domain.profile

/** Etiqueta que a equipe deu à pessoa pelo Discord. [color] é um nome de [ProfileTagColor]. */
data class ProfileTag(val text: String, val color: ProfileTagColor)

/** As mesmas cores de TAG_COLORS em src/domain/profile-tags.ts; ProfileTagTest confere as duas listas. */
enum class ProfileTagColor(val id: String, val face: Long, val ink: Long, val shade: Long) {
    Purple("roxo", 0xFF7C3AED, 0xFFFFF9EF, 0xFF51259B),
    Yellow("amarelo", 0xFFFACC15, 0xFF292432, 0xFFB88C13),
    Black("preto", 0xFF19171E, 0xFFFFFDF7, 0xFF514B5B),
    Blue("azul", 0xFF2563EB, 0xFFFFF9EF, 0xFF173F9C),
    Navy("marinho", 0xFF25416C, 0xFFFFF9EF, 0xFF172A48),
    Green("verde", 0xFF15803D, 0xFFFFF9EF, 0xFF0C5226),
    Red("vermelho", 0xFFC81E35, 0xFFFFF9EF, 0xFF861322),
    Orange("laranja", 0xFFFB7A29, 0xFF292432, 0xFFB34D10),
    Pink("rosa", 0xFFF28AB8, 0xFF292432, 0xFFB4527F),
    Cream("creme", 0xFFF1E2C4, 0xFF292432, 0xFFBFA777);

    companion object { fun of(id: String?) = entries.firstOrNull { it.id == id } }
}
