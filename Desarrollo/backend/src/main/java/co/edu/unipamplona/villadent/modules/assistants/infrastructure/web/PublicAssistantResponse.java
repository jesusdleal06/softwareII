package co.edu.unipamplona.villadent.modules.assistants.infrastructure.web;

/** Public card of the team: no email, phone, user id or Cloudinary public id. */
public record PublicAssistantResponse(Long id, String name, String position, String photoUrl, String description) {}
