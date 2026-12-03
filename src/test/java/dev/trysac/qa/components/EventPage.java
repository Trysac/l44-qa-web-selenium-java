package dev.trysac.qa.components;

import java.util.regex.Pattern;

/** The event detail screen and its booking dialog (port of L42 R7 helpers). */
public final class EventPage {

  private static final Pattern SEATS = Pattern.compile("\\d+");

  private final Ui ui;

  public EventPage(Ui ui) {
    this.ui = ui;
  }

  /** Opens {@code /events/{id}} and waits for the title and a loaded availability. */
  public EventPage open(String eventId) {
    ui.open("/events/" + eventId);
    ui.visible(TestId.EVENT_TITLE);
    ui.attributeMatches(TestId.AVAILABILITY, "data-seats-available", SEATS);
    return this;
  }

  /** Clicks Book and waits for the dialog. */
  public EventPage openBookingDialog() {
    ui.click(TestId.BOOK_BUTTON);
    ui.visible(TestId.BOOKING_DIALOG);
    return this;
  }

  /** The seats the availability badge reports. */
  public int seatsAvailable() {
    return Integer.parseInt(
        ui.visible(TestId.AVAILABILITY).getDomAttribute("data-seats-available"));
  }
}
