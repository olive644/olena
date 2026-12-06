package olenastudy.app.ui.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.data.account.*
import olenastudy.app.domain.profile.*
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Somente fixtures. Toques não seguem, bloqueiam, denunciam ou editam uma conta real. */
@RunWith(AndroidJUnit4::class)
class PublicProfileTouchDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private var event = ""
    private val person = SocialProfileData("ana.exemplo", "Ana Exemplo", "anonha", 1, 0, false, true, true,
        achievements = listOf("days-7", "general-agenda", "rounds-50"),
        achievementFavorites = listOf("days-7", "general-agenda", "rounds-50"),
        cardFavorites = listOf("major-17"), level = 6, coverId = "pride",
        details = SocialProfileDetails(6, "pride", SocialProfileStreaks(3, 0, 0), updatedAt = 1000))
    private fun render() {
        compose.setContent {
            OlenaTheme(reduceMotion = true) {
                PublicVisitSurface({ event = "closed" }, { event = "back" }) {
                    PublicProfileVisitContent(person,
                        onConnections = { event = it.name }, onFollow = { event = "follow" },
                        onBlock = { event = "block" }, onReport = { event = "report" }, now = 1001)
                }
            }
        }
    }
    private fun touch(text: String) {
        compose.onNodeWithText(text).performScrollTo().assertIsDisplayed().performTouchInput { click(center) }
        compose.waitForIdle()
    }
    private fun check(value: String) = compose.runOnIdle { assertEquals(value, event) }
    @Test fun close_center() { render(); compose.onNodeWithContentDescription("Fechar").performTouchInput { click(center) }; check("closed") }
    @Test fun back_center() { render(); compose.onNodeWithContentDescription("Voltar").performTouchInput { click(center) }; check("back") }
    @Test fun followers_center() { render(); touch("1 Seguidores"); check("Followers") }
    @Test fun visita_sem_pratica_nao_mostra_praticando() {
        compose.setContent {
            OlenaTheme(reduceMotion = true) {
                PublicVisitSurface({}, {}) {
                    PublicProfileVisitContent(person.copy(achievements = null, details = null), {}, {}, {}, {}, now = 1001)
                }
            }
        }
        compose.onNodeWithText("1 Seguidores").assertIsDisplayed()
        compose.onNodeWithTag("visit-practice").assertDoesNotExist()
    }
    @Test fun lista_dentro_da_visita_tem_uma_seta_so() {
        compose.setContent {
            OlenaTheme(reduceMotion = true) {
                PublicVisitSurface({}, {}) {
                    ConnectionsContent(ConnectionKind.Following, {}, {}, ConnectionsState.Loaded(emptyList()), showBack = false)
                }
            }
        }
        compose.onAllNodesWithContentDescription("Voltar").assertCountEquals(1)
    }
    @Test fun visita_tem_topo_com_avatar_e_contagens() {
        render()
        compose.onNodeWithTag("visit-hero").assertIsDisplayed()
        compose.onNodeWithContentDescription("Avatar de Ana Exemplo").assertIsDisplayed()
        compose.onNodeWithText("0 Seguindo").assertIsDisplayed()
        compose.onNodeWithTag("visit-practice").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithTag("visit-practices").assertIsDisplayed()
        compose.onNodeWithText("Pelo menos 50 rodadas").assertIsDisplayed()
    }
    @Test fun following_center() { render(); touch("0 Seguindo"); check("Following") }
    @Test fun follow_center() { render(); touch("Seguindo"); check("follow") }
    @Test fun safety_block_center() { render(); touch("Segurança do perfil"); compose.onNodeWithContentDescription("Bloquear usuário").performScrollTo().performTouchInput { click(center) }; check("block") }
    @Test fun safety_report_center() { render(); touch("Segurança do perfil"); compose.onNodeWithContentDescription("Denunciar usuário").performScrollTo().performTouchInput { click(center) }; check("report") }
    @Test fun streak_center_opens_detail() {
        render()
        compose.onNodeWithContentDescription("Pomodoro: 3 dias").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithContentDescription("Pomodoro: 3 dias").assert(hasStateDescription("Expandido"))
        compose.onNodeWithContentDescription("Pomodoro: 3 dias").performTouchInput { click(center) }
        compose.onNodeWithContentDescription("Pomodoro: 3 dias").assert(hasStateDescription("Recolhido"))
    }
    @Test fun achievements_header_opens_readonly_gallery() {
        render(); touch("Conquistas")
        compose.onNode(hasContentDescription("Conquistas") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        compose.onNodeWithContentDescription(compose.activity.getString(olenastudy.app.R.string.achievements_close_inspection))
            .performTouchInput { click(center) }
    }
    @Test fun achievement_slot_opens_inspection() {
        render()
        val title = achievementTitle(olenastudy.app.data.achievements.AchievementTotals.load(compose.activity)!!.achievements.first { it.id == "rounds-50" })
        compose.onNode(hasContentDescription(title) and hasClickAction()).performScrollTo().performTouchInput { click(center) }
        compose.onNode(hasText("Explorador das contas", substring = true) and hasAnyAncestor(isDialog())).assertIsDisplayed()
        compose.onNodeWithContentDescription(compose.activity.getString(olenastudy.app.R.string.achievements_close_inspection))
            .performTouchInput { click(center) }
        compose.onAllNodes(isDialog()).assertCountEquals(0)
    }
    @Test fun highlighted_card_opens_inspection() {
        render()
        compose.onNodeWithText("A Estrela").performScrollTo().performTouchInput { click(center) }
        compose.onAllNodes(hasText("A Estrela") and hasAnyAncestor(isDialog())).onFirst().assertIsDisplayed()
        compose.onNode(hasContentDescription("Fechar") and hasAnyAncestor(isDialog())).performTouchInput { click(center) }
    }
    @Test fun directory_person_row_opens_profile() {
        compose.setContent {
            OlenaTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ConnectionsContent(ConnectionKind.Following, {}, {},
                        ConnectionsState.Loaded(listOf(person.toPerson())), onVisit = { event = it.username })
                }
            }
        }
        compose.onNodeWithContentDescription(compose.activity.getString(olenastudy.app.R.string.social_visit_person, "ana.exemplo"))
            .performTouchInput { click(center) }
        check("ana.exemplo")
    }
    @Test fun public_follower_list_follows_instead_of_removing() {
        compose.setContent {
            OlenaTheme {
                ConnectionsContent(ConnectionKind.Followers, {}, {},
                    ConnectionsState.Loaded(listOf(person.copy(followed = false).toPerson())),
                    onFollow = { event = "follow" }, onRemoveFollower = { event = "remove" }, ownList = false)
            }
        }
        compose.onNodeWithContentDescription("Seguir @ana.exemplo").performTouchInput { click(center) }
        check("follow")
    }
    private fun directory() {
        compose.setContent {
            OlenaTheme(reduceMotion = true) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    var query by remember { mutableStateOf("") }
                    FriendsContent(query, { query = it }, null, { event = "search:$query" },
                        { event = "share" }, onContacts = { event = "contacts" })
                }
            }
        }
    }
    @Test fun directory_contacts_center() { directory(); touch("Escolher nos contatos"); check("contacts") }
    @Test fun directory_share_center() { directory(); touch("Compartilhar perfil"); check("share") }
    @Test fun directory_search_by_name_focuses_field() {
        directory(); touch("Buscar por nome")
        compose.onNode(hasSetTextAction()).assertIsFocused()
    }
    @Test fun directory_search_center_uses_query() {
        directory()
        compose.onNode(hasSetTextAction()).performTextInput("ana")
        touch("Buscar"); check("search:ana")
    }
    @Test fun directory_followers_tab_center() {
        compose.setContent {
            OlenaTheme {
                ConnectionsContent(ConnectionKind.Following, { event = it.name }, {}, ConnectionsState.Loaded(emptyList()))
            }
        }
        compose.onNodeWithText("Seguidores").performTouchInput { click(center) }; check("Followers")
    }
    @Test fun directory_back_center() {
        compose.setContent {
            OlenaTheme {
                ConnectionsContent(ConnectionKind.Following, {}, { event = "back" }, ConnectionsState.Loaded(emptyList()))
            }
        }
        compose.onNodeWithContentDescription(compose.activity.getString(olenastudy.app.R.string.social_back)).performTouchInput { click(center) }; check("back")
    }
}
