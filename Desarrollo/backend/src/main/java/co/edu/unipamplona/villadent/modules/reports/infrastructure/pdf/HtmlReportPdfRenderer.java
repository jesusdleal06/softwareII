package co.edu.unipamplona.villadent.modules.reports.infrastructure.pdf;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetPublicClinicProfileUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetPublicClinicProfileUseCase.PublicClinicProfile;
import co.edu.unipamplona.villadent.modules.reports.domain.model.Report;
import co.edu.unipamplona.villadent.modules.reports.domain.ports.drivens.ReportPdfRenderer;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Locale;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

/**
 * Builds the appointment report PDF. The report belongs to the clinic of the current work,
 * so the template receives that clinic's name and logo (S9) instead of the name of any
 * single clinic compiled into the template.
 */
@Component
public class HtmlReportPdfRenderer implements ReportPdfRenderer {

    /** Neutral mark packaged with the API (S9), used when the clinic sets no usable logo. */
    private static final String NEUTRAL_LOGO = "report/agendapro-logo.png";
    /** Neutral product name, for work that runs without a selected clinic (tests, tooling). */
    private static final String NEUTRAL_CLINIC_NAME = "AgendaPro";
    private static final String TEMPLATE = "appointment-report";
    private static final Locale COLOMBIA = Locale.forLanguageTag("es-CO");
    private static final DateTimeFormatter GENERATED_AT =
            DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm z", COLOMBIA);
    private final SpringTemplateEngine templates;
    private final GetPublicClinicProfileUseCase clinics;
    private final String neutralLogo;

    public HtmlReportPdfRenderer(SpringTemplateEngine templates, GetPublicClinicProfileUseCase clinics)
            throws IOException {
        this.templates = templates;
        this.clinics = clinics;
        this.neutralLogo = dataUri(NEUTRAL_LOGO);
    }

    @Override
    public byte[] render(Report report, String dentistName, ZonedDateTime generatedAt) {
        String html = html(report, dentistName, generatedAt);
        var output = new ByteArrayOutputStream();
        var renderer = new PdfRendererBuilder();
        renderer.withHtmlContent(html, null).toStream(output);
        try {
            renderer.run();
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to render the report PDF", exception);
        }
        return output.toByteArray();
    }

    /** The HTML the PDF is built from, so a test can read the clinic it carries. */
    String html(Report report, String dentistName, ZonedDateTime generatedAt) {
        PublicClinicProfile clinic = TenantContext.currentClinicId()
                .map(clinics::getById)
                .orElse(null);
        var context = new Context(COLOMBIA);
        context.setVariable("report", report);
        context.setVariable("dentistName", dentistName);
        context.setVariable("generatedAt", GENERATED_AT.format(generatedAt));
        context.setVariable("clinicName", clinic == null ? NEUTRAL_CLINIC_NAME : clinic.clinic().name());
        context.setVariable("logoUrl", logoUrl(clinic));
        return templates.process(TEMPLATE, context);
    }

    /**
     * The clinic logo (Cloudinary) when it is an absolute URL the PDF engine can fetch, and
     * the packaged neutral mark otherwise: a report never carries another clinic's brand,
     * and a relative path the engine cannot resolve would leave the header without a logo.
     */
    private String logoUrl(PublicClinicProfile clinic) {
        String logoUrl = clinic == null || clinic.branding() == null ? null : clinic.branding().logoUrl();
        return isAbsolute(logoUrl) ? logoUrl : neutralLogo;
    }

    private static boolean isAbsolute(String logoUrl) {
        return logoUrl != null && (logoUrl.startsWith("https://") || logoUrl.startsWith("http://"));
    }

    private static String dataUri(String resource) throws IOException {
        try (var input = new ClassPathResource(resource).getInputStream()) {
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(input.readAllBytes());
        }
    }
}
