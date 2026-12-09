package madstodolist.dto;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// 025 · Rejilla del calendario mensual.
// Tests unitarios puros: no arrancan Spring ni la base de datos.
public class CalendarioMesTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 9);
    private static final YearMonth DICIEMBRE_2026 = YearMonth.of(2026, 12);

    private TareaData tarea(long id, String titulo, LocalDate fechaLimite) {
        TareaData tarea = new TareaData();
        tarea.setId(id);
        tarea.setTitulo(titulo);
        tarea.setFechaLimite(fechaLimite);
        return tarea;
    }

    private CalendarioMes.DiaCalendario dia(CalendarioMes calendario, LocalDate fecha) {
        return calendario.getSemanas().stream()
                .flatMap(List::stream)
                .filter(dia -> dia.getFecha().equals(fecha))
                .findFirst()
                .orElseThrow(() -> new AssertionError("El día " + fecha + " no está en la rejilla"));
    }

    @Test
    public void laRejillaEmpiezaEnLunesYTerminaEnDomingo() {
        // WHEN diciembre de 2026 (empieza en martes y acaba en jueves)
        CalendarioMes calendario = CalendarioMes.de(DICIEMBRE_2026, Collections.emptyList(), HOY);

        // THEN 5 semanas completas: del lunes 30/11 al domingo 03/01
        assertThat(calendario.getSemanas()).hasSize(5);
        assertThat(calendario.getSemanas()).allSatisfy(semana -> assertThat(semana).hasSize(7));
        assertThat(calendario.getSemanas().get(0).get(0).getFecha()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(calendario.getSemanas().get(4).get(6).getFecha()).isEqualTo(LocalDate.of(2027, 1, 3));
    }

    @Test
    public void unMesQueEmpiezaEnLunesYTiene28DiasOcupaJusto4Semanas() {
        // WHEN febrero de 2027 (del lunes 1 al domingo 28)
        CalendarioMes calendario = CalendarioMes.de(YearMonth.of(2027, 2), Collections.emptyList(), HOY);

        // THEN 4 semanas y ningún día de otro mes
        assertThat(calendario.getSemanas()).hasSize(4);
        assertThat(calendario.getSemanas().get(0).get(0).getFecha()).isEqualTo(LocalDate.of(2027, 2, 1));
        assertThat(calendario.getSemanas()).allSatisfy(semana ->
                assertThat(semana).allSatisfy(dia -> assertThat(dia.isDelMes()).isTrue()));
    }

    @Test
    public void unMesPuedeOcuparSeisSemanas() {
        // WHEN agosto de 2026 (empieza en sábado y tiene 31 días)
        CalendarioMes calendario = CalendarioMes.de(YearMonth.of(2026, 8), Collections.emptyList(), HOY);

        // THEN necesita 6 semanas
        assertThat(calendario.getSemanas()).hasSize(6);
    }

    @Test
    public void losDiasDeOtrosMesesSeDistinguen() {
        CalendarioMes calendario = CalendarioMes.de(DICIEMBRE_2026, Collections.emptyList(), HOY);

        assertThat(dia(calendario, LocalDate.of(2026, 11, 30)).isDelMes()).isFalse();
        assertThat(dia(calendario, LocalDate.of(2026, 12, 1)).isDelMes()).isTrue();
        assertThat(dia(calendario, LocalDate.of(2027, 1, 1)).isDelMes()).isFalse();
    }

    @Test
    public void soloElDiaDeHoyEstaMarcadoComoHoy() {
        CalendarioMes calendario = CalendarioMes.de(DICIEMBRE_2026, Collections.emptyList(), HOY);

        assertThat(dia(calendario, HOY).isHoy()).isTrue();
        assertThat(calendario.getSemanas().stream().flatMap(List::stream)
                .filter(CalendarioMes.DiaCalendario::isHoy)).hasSize(1);
        assertThat(calendario.isMesActual()).isTrue();
    }

    @Test
    public void otroMesNoEsElMesActual() {
        CalendarioMes calendario = CalendarioMes.de(YearMonth.of(2027, 1), Collections.emptyList(), HOY);

        assertThat(calendario.isMesActual()).isFalse();
    }

    @Test
    public void losSabadosYDomingosSonFinDeSemana() {
        CalendarioMes calendario = CalendarioMes.de(DICIEMBRE_2026, Collections.emptyList(), HOY);

        assertThat(dia(calendario, LocalDate.of(2026, 12, 12)).isFinDeSemana()).isTrue();  // sábado
        assertThat(dia(calendario, LocalDate.of(2026, 12, 13)).isFinDeSemana()).isTrue();  // domingo
        assertThat(dia(calendario, LocalDate.of(2026, 12, 14)).isFinDeSemana()).isFalse(); // lunes
    }

    @Test
    public void cadaTareaApareceEnElDiaDeSuFechaLimite() {
        // GIVEN dos tareas el día 13 y una el 20
        List<TareaData> tareas = Arrays.asList(
                tarea(1, "Entregar P5", LocalDate.of(2026, 12, 13)),
                tarea(2, "Subir imagen Docker", LocalDate.of(2026, 12, 13)),
                tarea(3, "Defensa MADS", LocalDate.of(2026, 12, 20)));

        // WHEN
        CalendarioMes calendario = CalendarioMes.de(DICIEMBRE_2026, tareas, HOY);

        // THEN cada una está en su día, en el mismo orden, y el resto de días están vacíos
        assertThat(dia(calendario, LocalDate.of(2026, 12, 13)).getTareas())
                .extracting(TareaData::getTitulo)
                .containsExactly("Entregar P5", "Subir imagen Docker");
        assertThat(dia(calendario, LocalDate.of(2026, 12, 20)).getTareas())
                .extracting(TareaData::getTitulo)
                .containsExactly("Defensa MADS");
        assertThat(dia(calendario, LocalDate.of(2026, 12, 14)).getTareas()).isEmpty();
        assertThat(calendario.getTotalTareas()).isEqualTo(3);
    }

    @Test
    public void elMesAnteriorYElSiguienteCambianDeAñoCuandoToca() {
        CalendarioMes diciembre = CalendarioMes.de(DICIEMBRE_2026, Collections.emptyList(), HOY);
        CalendarioMes enero = CalendarioMes.de(YearMonth.of(2027, 1), Collections.emptyList(), HOY);

        assertThat(diciembre.getMesSiguiente()).isEqualTo(YearMonth.of(2027, 1));
        assertThat(enero.getMesAnterior()).isEqualTo(YearMonth.of(2026, 12));
    }

    @Test
    public void elTituloEsElMesYElAñoEnEspañol() {
        CalendarioMes calendario = CalendarioMes.de(DICIEMBRE_2026, Collections.emptyList(), HOY);

        assertThat(calendario.getTitulo()).isEqualTo("Diciembre 2026");
    }
}