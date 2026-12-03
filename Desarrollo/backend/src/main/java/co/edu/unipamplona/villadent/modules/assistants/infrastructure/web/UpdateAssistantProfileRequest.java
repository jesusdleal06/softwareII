package co.edu.unipamplona.villadent.modules.assistants.infrastructure.web;

public record UpdateAssistantProfileRequest(String firstName, String secondName, String firstSurname,
                                            String secondSurname, String position, String description) {}
