package co.edu.unipamplona.villadent.modules.assistants.infrastructure.web;

public record AssistantProfileResponse(Long id, String firstName, String secondName, String firstSurname,
                                       String secondSurname, String fullName, String position, String photoUrl,
                                       String description) {}
