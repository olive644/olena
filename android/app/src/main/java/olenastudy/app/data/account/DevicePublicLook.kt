package olenastudy.app.data.account

import android.content.Context
import kotlinx.coroutines.flow.first
import olenastudy.app.data.settings.ThemeSettings
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.ui.plan.ChessIslandStore

/** O personagem e o Elo guardados neste aparelho. O Elo só aparece para quem já jogou, e só quando os contadores são desta conta. */
class DevicePublicLook(context: Context) : PublicLookSource {
    private val app = context.applicationContext
    private val settings = ThemeSettings(app)
    private val prefs = app.getSharedPreferences("olena-public-look", Context.MODE_PRIVATE)

    override suspend fun look(uid: String, published: AvatarComposition?): PublicLook {
        val chess = ChessIslandStore(app)
        val elo = if (chess.ownsFor(uid) && chess.games > 0) chess.elo else 0
        val device = settings.snapshot.first().avatar
        return when (val choice = chooseAvatar(uid, device, published, prefs.getString("uid", null), prefs.getString("avatar", null))) {
            AvatarChoice.Keep -> { if (published != null) remember(uid, published); PublicLook(null, elo) }
            is AvatarChoice.Adopt -> { settings.setAvatar(choice.avatar); remember(uid, choice.avatar); PublicLook(null, elo) }
            is AvatarChoice.Publish -> PublicLook(choice.avatar, elo)
        }
    }

    override suspend fun avatarSent(uid: String, avatar: AvatarComposition) = remember(uid, avatar)

    private fun remember(uid: String, avatar: AvatarComposition) {
        prefs.edit().putString("uid", uid).putString("avatar", avatar.encode()).apply()
    }
}
