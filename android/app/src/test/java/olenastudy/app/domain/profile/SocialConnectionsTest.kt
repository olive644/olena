package olenastudy.app.domain.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialConnectionsTest {
    private val ana = SocialPerson("ana.lima", "Ana Lima", followsYou = true)
    private val beto = SocialPerson("beto_2", "Beto", followed = true)

    @Test
    fun `sem conta a lista e desconhecida e nunca vazia`() {
        assertEquals(ConnectionsView.SignedOut, ConnectionsState.SignedOut.view())
        assertTrue(ConnectionsState.SignedOut.view() != ConnectionsView.Empty)
    }

    @Test
    fun `so uma resposta real sem pessoas e lista vazia`() {
        assertEquals(ConnectionsView.Empty, ConnectionsState.Loaded(emptyList()).view())
        assertEquals(ConnectionsView.People, ConnectionsState.Loaded(listOf(ana, beto)).view())
    }

    @Test
    fun `carregando e falha nao viram lista vazia`() {
        assertEquals(ConnectionsView.Loading, ConnectionsState.Loading.view())
        assertEquals(ConnectionsView.Failed, ConnectionsState.Failed.view())
        assertEquals(ConnectionsView.NeedsHandle, ConnectionsState.NeedsHandle.view())
        assertEquals(ConnectionsView.Unavailable, ConnectionsState.Unavailable.view())
    }

    @Test
    fun `resposta so com dados invalidos e falha e nao lista vazia`() {
        val invalid = SocialPerson("Nome Com Espaco", "X")
        assertFalse(invalid.isValid())
        assertEquals(ConnectionsView.Failed, ConnectionsState.Loaded(listOf(invalid)).view())
    }

    @Test
    fun `pessoas invalidas somem e as validas ficam`() {
        val state = ConnectionsState.Loaded(listOf(SocialPerson("", "Sem arroba"), ana, SocialPerson("ok", "n".repeat(81))))
        assertEquals(listOf(ana), state.validPeople())
        assertEquals(ConnectionsView.People, state.view())
    }

    @Test
    fun `validacao segue o site arroba de 1 a 30 e nome ate 80`() {
        assertTrue(SocialPerson("a", "A").isValid())
        assertTrue(SocialPerson("a".repeat(30), "n".repeat(80)).isValid())
        assertFalse(SocialPerson("a".repeat(31), "A").isValid())
        assertFalse(SocialPerson("MAIUSCULA", "A").isValid())
        assertFalse(SocialPerson("ok", " ").isValid())
    }

    @Test
    fun `acao da linha nos seus seguidores remove e nas outras alterna seguir`() {
        assertEquals(ConnectionAction.RemoveFollower, connectionAction(true, ana))
        assertEquals(ConnectionAction.RemoveFollower, connectionAction(true, beto))
        assertEquals(ConnectionAction.Follow, connectionAction(false, ana))
        assertEquals(ConnectionAction.Unfollow, connectionAction(false, beto))
    }
}
