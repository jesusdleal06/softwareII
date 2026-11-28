package co.edu.unipamplona.villadent.modules.clinics.domain.model;

/** Everything an auxiliary can edit about the public profile of a clinic. */
public record ClinicSettings(
        String name,
        String shortName,
        String address,
        String phone,
        String whatsapp,
        String timeZone,
        String countryCode,
        ClinicSchedule schedule,
        ClinicBranding branding,
        String privacyPolicy,
        ReminderTimes reminderTimes) {
}
