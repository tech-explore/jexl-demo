package org.xplore.bluesky.poc.jexl.examples;

import java.util.Map;

import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;
import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;

/*
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 18/12/2026 (Friday) 11:10
 */
public final class EmailRenderingExample {

  private static final String SUBJECT_TEMPLATE =
    "Appointment confirmation - ${appointmentReference}";

  private static final String TEXT_TEMPLATE = """
    Hello ${recipientName},

    Your appointment has been confirmed.

    Appointment reference: ${appointmentReference}
    Date: ${appointmentDate}
    Time: ${appointmentTime}
    Location: ${location}

    Thank you,
    Customer Support
    """;

  private static final String HTML_TEMPLATE = """
    <!DOCTYPE html>
    <html>
    <body>
      <h2>Appointment confirmation</h2>
      <p>Hello ${recipientName},</p>
      <p>Your appointment has been confirmed.</p>
      <table>
        <tr><td>Reference</td><td>${appointmentReference}</td></tr>
        <tr><td>Date</td><td>${appointmentDate}</td></tr>
        <tr><td>Time</td><td>${appointmentTime}</td></tr>
        <tr><td>Location</td><td>${location}</td></tr>
      </table>
      <p>Thank you,<br/>Customer Support</p>
    </body>
    </html>
    """;

  private EmailRenderingExample() {
  }

  public static RenderingContext setRenderingContext(
    String recipientName,
    String appointmentReference,
    String appointmentDate,
    String appointmentTime,
    String location) {

    return new RenderingContext(Map.of(
      "recipientName", recipientName,
      "appointmentReference", appointmentReference,
      "appointmentDate", appointmentDate,
      "appointmentTime", appointmentTime,
      "location", location
    ));
  }

  public static String renderSubject(
    ExpressionTemplateRenderer renderer,
    RenderingContext context) {

    return renderer.renderPlainText(SUBJECT_TEMPLATE, context);
  }

  public static String renderPlainTextBody(
    ExpressionTemplateRenderer renderer,
    RenderingContext context) {

    return renderer.renderPlainText(TEXT_TEMPLATE, context);
  }

  public static String renderHtmlBody(
    ExpressionTemplateRenderer renderer,
    RenderingContext context) {

    return renderer.renderHtml(HTML_TEMPLATE, context);
  }

  public static void main(String[] args) {
    RenderingContext context = setRenderingContext(
      "Alex Morgan",
      "APT-2026-1042",
      "22 December 2026",
      "10:30",
      "Helsinki Medical Centre"
    );

    try (ExpressionTemplateRenderer renderer =
           new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

      String subject = renderSubject(renderer, context);
      String textBody = renderPlainTextBody(renderer, context);
      String htmlBody = renderHtmlBody(renderer, context);

      System.out.println("========== EMAIL SUBJECT ==========");
      System.out.println(subject);

      System.out.println("\n========== PLAIN-TEXT BODY ==========");
      System.out.println(textBody);

      System.out.println("\n========== HTML BODY ==========");
      System.out.println(htmlBody);
    }
  }
}
