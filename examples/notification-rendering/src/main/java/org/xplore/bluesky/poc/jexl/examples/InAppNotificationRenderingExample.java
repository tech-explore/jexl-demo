package org.xplore.bluesky.poc.jexl.examples;

import java.util.Map;

import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;
import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;

/*
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 18/12/2026 (Friday) 11:10
 */
public final class InAppNotificationRenderingExample {

  private static final String TITLE_TEMPLATE =
    "Appointment confirmed";

  private static final String MESSAGE_TEMPLATE = """
    Hello ${recipientName}, your appointment \
    ${appointmentReference} is confirmed for \
    ${appointmentDate} at ${appointmentTime}.
    """;

  private static final String DETAIL_TEMPLATE = """
    $$if (hasLocation)
    Location: ${location}
    $$else
    Location details will be shared separately.
    $$endif
    """;

  private InAppNotificationRenderingExample() {
  }

  public static RenderingContext setRenderingContext(
    String recipientName,
    String appointmentReference,
    String appointmentDate,
    String appointmentTime,
    boolean hasLocation,
    String location) {

    return new RenderingContext(Map.of(
      "recipientName", recipientName,
      "appointmentReference", appointmentReference,
      "appointmentDate", appointmentDate,
      "appointmentTime", appointmentTime,
      "hasLocation", hasLocation,
      "location", location
    ));
  }

  public static String renderTitle(
    ExpressionTemplateRenderer renderer,
    RenderingContext context) {

    return renderer.renderPlainText(TITLE_TEMPLATE, context);
  }

  public static String renderMessage(
    ExpressionTemplateRenderer renderer,
    RenderingContext context) {

    return renderer.renderPlainText(MESSAGE_TEMPLATE, context);
  }

  public static String renderDetails(
    ExpressionTemplateRenderer renderer,
    RenderingContext context) {

    return renderer.renderPlainText(DETAIL_TEMPLATE, context);
  }

  public static void main(String[] args) {
    RenderingContext context = setRenderingContext(
      "Alex Morgan",
      "APT-2026-1042",
      "22 December 2026",
      "10:30",
      true,
      "Helsinki Medical Centre"
    );

    try (ExpressionTemplateRenderer renderer =
           new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

      String title = renderTitle(renderer, context);
      String message = renderMessage(renderer, context);
      String details = renderDetails(renderer, context);

      System.out.println("========== IN-APP NOTIFICATION ==========");
      System.out.println("Title: " + title);
      System.out.println("Message: " + message);
      System.out.println(details);
    }
  }
}
