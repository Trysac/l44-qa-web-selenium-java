package dev.trysac.qa.tools;

/** A results file cannot be scored; the message names the file and the reason (SPEC R3). */
public class ScoreboardException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public ScoreboardException(String message) {
    super(message);
  }

  public ScoreboardException(String message, Throwable cause) {
    super(message, cause);
  }
}
