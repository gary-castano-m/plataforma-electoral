package co.plataformaelectoral.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class UsuarioTest {

    private static final Instant AHORA = Instant.parse("2026-12-31T12:00:00Z");
    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();

    @ParameterizedTest
    @EnumSource(names = {"CLIENTE", "ASISTENTE_DE_CLIENTE"})
    void losDelClienteVanEnUnaSolaCampana(Rol rol) {
        assertThat(nuevo(rol, Set.of(A)).alcanza(A)).isTrue();
        assertThat(nuevo(rol, Set.of(A)).alcanza(B)).isFalse();
        assertThatThrownBy(() -> nuevo(rol, Set.of())).hasMessageContaining("una sola campaña");
        assertThatThrownBy(() -> nuevo(rol, Set.of(A, B))).hasMessageContaining("una sola campaña");
    }

    @Test
    void elAsistenteLlegaSoloALasQueLeAsignen() {
        assertThat(nuevo(Rol.ASISTENTE, Set.of()).alcanza(A)).isFalse();
        assertThat(nuevo(Rol.ASISTENTE, Set.of(A)).alcanza(B)).isFalse();
        assertThat(nuevo(Rol.ASISTENTE, Set.of(A, B)).alcanza(B)).isTrue();
    }

    @Test
    void hayUnSoloAdministradorYNoSePuedeQuedarPorFuera() {
        Usuario gary = Usuario.administrador("gary", AHORA);

        assertThat(gary.alcanza(A)).isTrue();
        assertThatThrownBy(() -> nuevo(Rol.ADMINISTRADOR, Set.of())).hasMessage("Solo hay un administrador.");
        assertThatThrownBy(() -> gary.activar(false)).hasMessageContaining("no se puede desactivar");
        assertThatThrownBy(() -> gary.con("gary", "Gary", Rol.CLIENTE, Set.of(A))).hasMessageContaining("dejar de serlo");
        assertThatThrownBy(() -> nuevo(Rol.CLIENTE, Set.of(A)).con("eva", "Eva", Rol.ADMINISTRADOR, Set.of()))
                .hasMessage("Solo hay un administrador.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ab", "marta perez", "márta", ".marta"})
    void unUsuarioQueNoSirve(String usuario) {
        assertThatThrownBy(() -> Usuario.nuevo(usuario, "Marta", Rol.ASISTENTE, Set.of(), AHORA))
                .hasMessageContaining("sin tildes ni espacios");
    }

    @Test
    void elUsuarioSeGuardaEnMinusculas() {
        assertThat(Usuario.nuevo(" Marta.Perez ", "Marta", Rol.ASISTENTE, Set.of(), AHORA).usuario()).isEqualTo("marta.perez");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "corta", "aaaaaaaaaaaaaaaa", "hola eva.gil hola", "ñññññññññññññññññññññññññññññññññññññabcdef"})
    void unaClaveQueNoSirve(String clave) {
        Usuario eva = Usuario.nuevo("eva.gil", "Eva Gil", Rol.CLIENTE, Set.of(A), AHORA);
        assertThatThrownBy(() -> Clave.exigirQueSirva(clave, eva)).isInstanceOf(ReglaIncumplida.class);
    }

    @Test
    void laTemporalSePuedeCopiarAManoYNuncaEsLaMisma() {
        assertThat(Clave.temporal()).matches("[a-hj-km-np-z2-9]{4}-[a-hj-km-np-z2-9]{4}-[a-hj-km-np-z2-9]{4}")
                .isNotEqualTo(Clave.temporal());
    }

    private static Usuario nuevo(Rol rol, Set<UUID> campanas) {
        return Usuario.nuevo("eva", "Eva", rol, campanas, AHORA);
    }
}
