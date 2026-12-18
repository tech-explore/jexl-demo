package org.xplore.bluesky.poc.jexl.examples;

import java.util.Map;

import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;
import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;

/*
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 18/12/2026 (Friday) 11:10
 */
public final class SmsRenderingExample {

  private static final String SMS_TEMPLATE = """
    Hello ${recipientName}, your appointment is confirmed for \
    ${appointmentDate} at ${appointmentTime}. \
    Reference: ${appointmentReference}.
    """;

  private SmsRenderingExample() {
  }

  public static RenderingContext setRenderingContext(
    String recipientName,
    String appointmentReference,
    String appointmentDate,
    String appointmentTime) {

    return new RenderingContext(Map.of(
      "recipientName", recipientName,
      "appointmentReference", appointmentReference,
      "appointmentDate", appointmentDate,
      "appointmentTime", appointmentTime
    ));
  }

  public static String renderMessage(
    ExpressionTemplateRenderer renderer,
    RenderingContext context) {

    return renderer.renderPlainText(SMS_TEMPLATE, context);
  }

  public static void main(String[] args) {
    RenderingContext context = setRenderingContext(
      "Alex Morgan",
      "APT-2026-1042",
      "22 December 2026",
      "10:30"
    );

    try (ExpressionTemplateRenderer renderer =
           new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

      String message = renderMessage(renderer, context);

      System.out.println("========== SMS MESSAGE ==========");
      System.out.println(message);
      System.out.println("Character count: " + message.length());
    }
  }
}
