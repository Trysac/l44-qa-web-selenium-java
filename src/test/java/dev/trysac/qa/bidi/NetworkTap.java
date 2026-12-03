package dev.trysac.qa.bidi;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.bidi.module.Network;
import org.openqa.selenium.bidi.network.AddInterceptParameters;
import org.openqa.selenium.bidi.network.BeforeRequestSent;
import org.openqa.selenium.bidi.network.BytesValue;
import org.openqa.selenium.bidi.network.ContinueRequestParameters;
import org.openqa.selenium.bidi.network.Header;
import org.openqa.selenium.bidi.network.InterceptPhase;
import org.openqa.selenium.bidi.network.ProvideResponseParameters;
import org.openqa.selenium.bidi.network.ResponseDetails;

/**
 * WebDriver BiDi network module: records every request the page sends and, once a rule is added,
 * intercepts requests in the {@code beforeRequestSent} phase to fulfil, fail, delay or hold them.
 * Handlers run on virtual threads, never on the BiDi listener thread, so a held request does not
 * block other events.
 */
public final class NetworkTap implements AutoCloseable {

  /** {@code /api/v1/orgs/{org}/events/{event}/bookings}. */
  public static final Pattern BOOKINGS =
      Pattern.compile("/api/v1/orgs/[^/]+/events/[^/]+/bookings$");

  /** {@code /api/v1/orgs/{org}/events/{event}/availability}. */
  public static final Pattern AVAILABILITY =
      Pattern.compile("/api/v1/orgs/[^/]+/events/[^/]+/availability$");

  /** A request the page sent, with lower-cased header names. */
  public record Request(String id, String method, String url, Map<String, String> headers) {
    /** The URL path; empty for opaque ({@code data:}, {@code blob:}) or unparsable URLs. */
    public String path() {
      try {
        String path = URI.create(url).getPath();
        return path == null ? "" : path;
      } catch (IllegalArgumentException e) {
        return "";
      }
    }

    public Optional<String> header(String name) {
      return Optional.ofNullable(headers.get(name.toLowerCase(Locale.ROOT)));
    }
  }

  /** A completed response, keyed by its request, with lower-cased header names. */
  public record Response(Request request, int status, Map<String, String> headers) {
    public Optional<String> header(String name) {
      return Optional.ofNullable(headers.get(name.toLowerCase(Locale.ROOT)));
    }
  }

  /** What a rule does with a held request; call exactly one of the actions. */
  public interface Handler {
    void handle(Held held);
  }

  /** A request held by the interceptor. */
  public final class Held {
    private final Request request;

    Held(Request request) {
      this.request = request;
    }

    public Request request() {
      return request;
    }

    /** Lets the request through unchanged. */
    public void proceed() {
      network.continueRequest(new ContinueRequestParameters(request.id()));
    }

    /** Answers with a JSON (or problem+json) body without reaching the server. */
    public void respond(int status, String contentType, String body) {
      network.provideResponse(
          new ProvideResponseParameters(request.id())
              .statusCode(status)
              .headers(
                  List.of(
                      new Header(
                          "content-type", new BytesValue(BytesValue.Type.STRING, contentType)),
                      new Header(
                          "content-length",
                          new BytesValue(
                              BytesValue.Type.STRING,
                              String.valueOf(body.getBytes(StandardCharsets.UTF_8).length)))))
              .body(new BytesValue(BytesValue.Type.STRING, body)));
    }

    /** Answers with an RFC 9457 problem: {@code {type, title: code, status, code}}. */
    public void problem(int status, String code) {
      respond(
          status,
          "application/problem+json",
          "{\"type\":\"about:blank\",\"title\":\""
              + code
              + "\",\"status\":"
              + status
              + ",\"code\":\""
              + code
              + "\"}");
    }

    /** Fails the request as a network error. */
    public void fail() {
      network.failRequest(request.id());
    }
  }

  private record Rule(Predicate<Request> match, Handler handler, AtomicInteger left) {}

  /** A latch a rule waits on: the test opens it when it is ready for the response. */
  public static final class Gate {
    private final CompletableFuture<Void> open = new CompletableFuture<>();

    public void release() {
      open.complete(null);
    }

    /** Runs {@code then} once the gate opens (or the tap closes). */
    public void then(Runnable then) {
      open.thenRun(then);
    }
  }

  private final Network network;
  private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();
  private final List<Request> requests = new CopyOnWriteArrayList<>();
  private final List<Response> responses = new CopyOnWriteArrayList<>();
  private final List<Rule> rules = new CopyOnWriteArrayList<>();
  private final List<Gate> gates = new CopyOnWriteArrayList<>();
  private volatile boolean intercepting;
  private String interceptId;

  public NetworkTap(WebDriver driver) {
    network = new Network(driver);
    network.onBeforeRequestSent(this::onRequest);
    network.onResponseCompleted(this::onResponse);
  }

  private static Map<String, String> headers(List<Header> list) {
    Map<String, String> headers = new LinkedHashMap<>();
    for (Header h : list) {
      headers.put(h.getName().toLowerCase(Locale.ROOT), h.getValue().getValue());
    }
    return Map.copyOf(headers);
  }

  private static Request request(org.openqa.selenium.bidi.network.RequestData data) {
    return new Request(
        data.getRequestId(), data.getMethod(), data.getUrl(), headers(data.getHeaders()));
  }

  private void onResponse(ResponseDetails event) {
    var data = event.getResponseData();
    responses.add(
        new Response(request(event.getRequest()), data.getStatus(), headers(data.getHeaders())));
  }

  private void onRequest(BeforeRequestSent event) {
    Request request = request(event.getRequest());
    requests.add(request);
    if (!event.isBlocked()) {
      return;
    }
    Held held = new Held(request);
    Handler handler = Held::proceed;
    for (Rule rule : rules) {
      if (rule.match().test(request) && rule.left().getAndUpdate(n -> n > 0 ? n - 1 : n) != 0) {
        handler = rule.handler();
        break;
      }
    }
    Handler chosen = handler;
    workers.execute(() -> {
      try {
        chosen.handle(held);
      } catch (RuntimeException e) {
        // Do not leave the page waiting on a request no handler will answer.
        try {
          held.fail();
        } catch (RuntimeException alreadyAnswered) {
          e.addSuppressed(alreadyAnswered);
        }
        throw e;
      } finally {
        // A throwing handler still spends its rule; without this the intercept would stay on.
        releaseWhenSpent();
      }
    });
  }

  /**
   * Removes the intercept once every rule is spent. ChromeDriver runs a session's commands one at a
   * time, so a held document request during a classic navigation would deadlock the session.
   */
  private synchronized void releaseWhenSpent() {
    if (intercepting && rules.stream().allMatch(r -> r.left().get() == 0)) {
      network.removeIntercept(interceptId);
      intercepting = false;
    }
  }

  /**
   * Applies {@code handler} to every matching request from now on. The rule is never spent, so the
   * intercept stays on until {@link #close()}: no reload or classic navigation after it (see {@link
   * #releaseWhenSpent()}).
   */
  public NetworkTap on(Predicate<Request> match, Handler handler) {
    return add(match, handler, -1);
  }

  /** Applies {@code handler} to the next {@code times} matching requests only. */
  public NetworkTap on(Predicate<Request> match, int times, Handler handler) {
    return add(match, handler, times);
  }

  private synchronized NetworkTap add(Predicate<Request> match, Handler handler, int times) {
    rules.add(new Rule(match, handler, new AtomicInteger(times)));
    if (!intercepting) {
      interceptId =
          network.addIntercept(new AddInterceptParameters(InterceptPhase.BEFORE_REQUEST_SENT));
      intercepting = true;
    }
    return this;
  }

  /** A new closed gate, opened by {@link Gate#release()} or when the tap closes. */
  public Gate gate() {
    Gate gate = new Gate();
    gates.add(gate);
    return gate;
  }

  /** Requests recorded so far that match. */
  public List<Request> requests(Predicate<Request> match) {
    List<Request> out = new ArrayList<>();
    for (Request r : requests) {
      if (match.test(r)) {
        out.add(r);
      }
    }
    return out;
  }

  /** Responses completed so far whose request matches. */
  public List<Response> responses(Predicate<Request> match) {
    List<Response> out = new ArrayList<>();
    for (Response r : responses) {
      if (match.test(r.request())) {
        out.add(r);
      }
    }
    return out;
  }

  /** Matches a method and a path pattern. */
  public static Predicate<Request> matching(String method, Pattern path) {
    return r -> r.method().equalsIgnoreCase(method) && path.matcher(r.path()).find();
  }

  /** {@code POST .../bookings}. */
  public static Predicate<Request> bookingPost() {
    return matching("POST", BOOKINGS);
  }

  /** {@code GET .../availability}. */
  public static Predicate<Request> availability() {
    return matching("GET", AVAILABILITY);
  }

  @Override
  public void close() {
    // Open the gates and drop the intercept first, so no request stays blocked while the handlers
    // are interrupted; then stop the workers and the BiDi listeners.
    gates.forEach(Gate::release);
    synchronized (this) {
      if (intercepting) {
        network.removeIntercept(interceptId);
        intercepting = false;
      }
    }
    workers.shutdownNow();
    network.close();
  }
}
