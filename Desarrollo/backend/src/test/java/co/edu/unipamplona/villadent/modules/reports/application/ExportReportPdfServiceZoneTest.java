package co.edu.unipamplona.villadent.modules.reports.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import co.edu.unipamplona.villadent.modules.reports.domain.ports.drivens.GeneratedReportRepository;
import co.edu.unipamplona.villadent.modules.reports.domain.ports.drivens.ReportPeople;
import co.edu.unipamplona.villadent.modules.reports.domain.ports.drivens.ReportPdfRenderer;
import co.edu.unipamplona.villadent.modules.reports.domain.ports.drivens.ReportStorage;
import co.edu.unipamplona.villadent.modules.reports.domain.ports.drivers.GenerateReportUseCase;
import co.edu.unipamplona.villadent.shared.clock.ClockConfig;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ExportReportPdfServiceZoneTest {

    @Test
    @DisplayName("The report's generation time stays in the clinic's local time")
    void reportTimeIsLocal() {
        var renderer = mock(ReportPdfRenderer.class);
        var service = new ExportReportPdfService(mock(GenerateReportUseCase.class), mock(ReportPeople.class),
                renderer, mock(ReportStorage.class), mock(GeneratedReportRepository.class),
                new ClockConfig().clock());

        service.export(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 2), null, 1L);

        var at = ArgumentCaptor.forClass(ZonedDateTime.class);
        verify(renderer).render(any(), eq("Todos"), at.capture());
        assertThat(at.getValue().getOffset()).isEqualTo(ZoneOffset.ofHours(-5));
    }
}
