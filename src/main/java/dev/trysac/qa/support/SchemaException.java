package dev.trysac.qa.support;

/** A document does not satisfy its JSON Schema, or the schema cannot be loaded. */
public class SchemaException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public SchemaException(String message) {
    super(message);
  }

  public SchemaException(String message, Throwable cause) {
    super(message, cause);
  }
}
