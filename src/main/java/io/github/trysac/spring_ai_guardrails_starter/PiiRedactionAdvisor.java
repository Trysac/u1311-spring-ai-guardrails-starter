package io.github.trysac.spring_ai_guardrails_starter;

import java.util.Objects;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Guardrail that redacts personally identifiable information (e-mail addresses, phone numbers and
 * Luhn-checked card numbers) before the request reaches the chat model. Redaction rewrites the
 * request; it never rejects it.
 */
public final class PiiRedactionAdvisor implements Advisor {

  /** Stable advisor name. */
  public static final String NAME = "pii-redaction";

  private static final Pattern EMAIL =
      Pattern.compile("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+\\b");
  private static final Pattern CARD = Pattern.compile("(?<!\\d)(?:\\d[ -]?){12,18}\\d(?!\\d)");
  private static final Pattern PHONE =
      Pattern.compile(
          "(?<!\\d)(?:\\+\\d{1,3}[ .-]?)?(?:\\(\\d{2,4}\\)[ .-]?|\\d{2,4}[ .-])?\\d{3}[ .-]?\\d{4}(?:[ .-]?\\d{2,4})?(?!\\d)");
  private static final Pattern SEPARATOR = Pattern.compile("[ .()+\\-]");

  private final Properties properties;
  private final GuardrailMetrics metrics;

  /**
   * Configuration of the PII redaction guardrail.
   *
   * @param enabled whether the guardrail is enabled
   * @param emails whether e-mail addresses are redacted
   * @param phoneNumbers whether phone numbers are redacted
   * @param cardNumbers whether Luhn-valid card numbers are redacted
   * @param replacement the text every detection is replaced with
   */
  public record Properties(
      @DefaultValue("true") boolean enabled,
      @DefaultValue("true") boolean emails,
      @DefaultValue("true") boolean phoneNumbers,
      @DefaultValue("true") boolean cardNumbers,
      @DefaultValue("[REDACTED]") String replacement) {

    /**
     * Returns the default configuration: every detector enabled, replacement "[REDACTED]".
     *
     * @return the default configuration
     */
    public static Properties defaults() {
      return new Properties(true, true, true, true, "[REDACTED]");
    }

    /** Validates the settings and fills defaults. */
    public Properties {
      if (replacement == null || replacement.isBlank()) {
        throw new IllegalArgumentException("replacement must not be blank");
      }
    }
  }

  /**
   * Creates the advisor with a no-op metrics sink.
   *
   * @param properties the configuration
   * @throws NullPointerException when {@code properties} is null
   */
  public PiiRedactionAdvisor(Properties properties) {
    this(properties, GuardrailMetrics.NOOP);
  }

  /**
   * Creates the advisor.
   *
   * @param properties the configuration
   * @param metrics the violation metrics sink
   * @throws NullPointerException when {@code properties} or {@code metrics} is null
   */
  public PiiRedactionAdvisor(Properties properties, GuardrailMetrics metrics) {
    this.properties = Objects.requireNonNull(properties, "properties");
    this.metrics = Objects.requireNonNull(metrics, "metrics");
  }

  @Override
  public String getName() {
    return NAME;
  }

  @Override
  public String advise(AdvisedRequest request, AdvisorChain chain) {
    Objects.requireNonNull(request, "request");
    Objects.requireNonNull(chain, "chain");
    String text = request.userText();
    if (properties.emails()) {
      text = EMAIL.matcher(text).replaceAll(Matcher.quoteReplacement(properties.replacement()));
    }
    if (properties.cardNumbers()) {
      text = redactMatches(text, CARD, this::isCardNumber);
    }
    if (properties.phoneNumbers()) {
      text = redactMatches(text, PHONE, this::isPhoneNumber);
    }
    if (!text.equals(request.userText())) {
      metrics.recordViolation(NAME, "pii_redacted");
    }
    return chain.next(request.withUserText(text));
  }

  private String redactMatches(String text, Pattern pattern, Predicate<String> accept) {
    Matcher matcher = pattern.matcher(text);
    if (!matcher.find()) {
      return text;
    }
    StringBuilder result = new StringBuilder();
    int last = 0;
    do {
      if (accept.test(matcher.group())) {
        result.append(text, last, matcher.start()).append(properties.replacement());
        last = matcher.end();
      }
    } while (matcher.find());
    result.append(text, last, text.length());
    return result.toString();
  }

  private boolean isCardNumber(String candidate) {
    String digits = candidate.replaceAll("\\D", "");
    return digits.length() >= 13 && digits.length() <= 19 && luhnValid(digits);
  }

  private boolean isPhoneNumber(String candidate) {
    String digits = candidate.replaceAll("\\D", "");
    if (digits.length() < 7 || digits.length() > 15) {
      return false;
    }
    return digits.length() >= 10 || SEPARATOR.matcher(candidate).find();
  }

  private static boolean luhnValid(String digits) {
    int sum = 0;
    boolean alternate = false;
    for (int i = digits.length() - 1; i >= 0; i--) {
      int digit = digits.charAt(i) - '0';
      if (alternate) {
        digit *= 2;
        if (digit > 9) {
          digit -= 9;
        }
      }
      sum += digit;
      alternate = !alternate;
    }
    return sum % 10 == 0;
  }
}
