package madstodolist.dto;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

// Tests unitarios (sin Spring ni BD) de la regla "tarea vencida" de la HU011
public class TareaDataTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 7);

    private TareaData tarea(LocalDate fechaLimite, boolean completada) {
        TareaData tarea = new TareaData();
        tarea.setTitulo("Tarea");
        tarea.setFechaLimite(fechaLimite);
        tarea.setCompletada(completada);
        return tarea;
    }

    @Test
    public void tareaPendienteConFechaPasadaEstaVencida() {
        assertThat(tarea(HOY.minusDays(1), false).isVencidaEn(HOY)).isTrue();
    }

    @Test
    public void tareaQueVenceHoyNoEstaVencida() {
        assertThat(tarea(HOY, false).isVencidaEn(HOY)).isFalse();
    }

    @Test
    public void tareaSinFechaLimiteNoEstaVencida() {
        assertThat(tarea(null, false).isVencidaEn(HOY)).isFalse();
    }

    @Test
    public void tareaCompletadaNuncaEstaVencida() {
        assertThat(tarea(HOY.minusDays(10), true).isVencidaEn(HOY)).isFalse();
    }
}
