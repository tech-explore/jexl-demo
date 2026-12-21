
package org.xplore.bluesky.poc.jexl.examples;

/*
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 18/12/2026 (Friday) 07:06
 */

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.xplore.bluesky.poc.notification.rendering.ExpressionValidationException;
import org.xplore.bluesky.poc.notification.rendering.RenderedOutputLimitException;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;

class NotificationRenderingExamplesTest {

  @Test
  void shouldRenderEmailSubject() {
    var context = EmailRenderingExample.setRenderingContext(
      "Alex Morgan",
      "APT-2026-1042",
      "22 December 2026",
      "10:30",
      "Helsinki Medical Centre"
    );

    try (var renderer = createRenderer()) {
      String subject = EmailRenderingExample.renderSubject(renderer, context);

      assertTrue(
        subject.contains("Appointment confirmation - APT-2026-1042"),
        subject
      );
    }
  }

  @Test
  void shouldRenderEmailPlainTextBody() {
    var context = EmailRenderingExample.setRenderingContext(
      "Alex Morgan",
      "APT-2026-1042",
      "22 December 2026",
      "10:30",
      "Helsinki Medical Centre"
    );

    try (var renderer = createRenderer()) {
      String body = EmailRenderingExample.renderPlainTextBody(renderer, context);

      assertAll(
        () -> assertTrue(body.contains("Hello Alex Morgan"), body),
        () -> assertTrue(body.contains("APT-2026-1042"), body),
        () -> assertTrue(body.contains("22 December 2026"), body),
        () -> assertTrue(body.contains("10:30"), body),
        () -> assertTrue(body.contains("Helsinki Medical Centre"), body)
      );
    }
  }

  @Test
  void shouldRenderHtmlEmailBodyAndEncodeDynamicValues() {
    var context = EmailRenderingExample.setRenderingContext(
      "Alex <Morgan> & Associates",
      "APT-2026-1042",
      "22 December 2026",
      "10:30",
      "Helsinki Medical Centre"
    );

    try (var renderer = createRenderer()) {
      String body = EmailRenderingExample.renderHtmlBody(renderer, context);

      assertAll(
        () -> assertTrue(body.contains("<html>"), body),
        () -> assertTrue(body.contains("APT-2026-1042"), body),
        () -> assertTrue(body.contains("Helsinki Medical Centre"), body),
        () -> assertFalse(body.contains("Alex <Morgan> & Associates"), body),
        () -> assertTrue(body.contains("&lt;Morgan&gt;"), body),
        () -> assertTrue(body.contains("&amp; Associates"), body)
      );
    }
  }

  @Test
  void shouldRenderSmsMessage() {
    var context = SmsRenderingExample.setRenderingContext(
      "Alex Morgan",
      "APT-2026-1042",
      "22 December 2026",
      "10:30"
    );

    try (var renderer = createRenderer()) {
      String message = SmsRenderingExample.renderMessage(renderer, context);

      assertAll(
        () -> assertTrue(message.contains("Hello Alex Morgan"), message),
        () -> assertTrue(message.contains("22 December 2026"), message),
        () -> assertTrue(message.contains("10:30"), message),
        () -> assertTrue(message.contains("APT-2026-1042"), message)
      );
    }
  }

  @Test
  void shouldRenderInAppNotificationWithLocation() {
    var context = InAppNotificationRenderingExample.setRenderingContext(
      "Alex Morgan",
      "APT-2026-1042",
      "22 December 2026",
      "10:30",
      true,
      "Helsinki Medical Centre"
    );

    try (var renderer = createRenderer()) {
      String title = InAppNotificationRenderingExample.renderTitle(renderer, context);
      String message = InAppNotificationRenderingExample.renderMessage(renderer, context);
      String details = InAppNotificationRenderingExample.renderDetails(renderer, context);

      assertAll(
        () -> assertTrue(title.contains("Appointment confirmed"), title),
        () -> assertTrue(message.contains("Alex Morgan"), message),
        () -> assertTrue(message.contains("APT-2026-1042"), message),
        () -> assertTrue(message.contains("22 December 2026"), message),
        () -> assertTrue(details.contains("Helsinki Medical Centre"), details)
      );
    }
  }

  @Test
  void shouldRenderInAppNotificationWithoutLocation() {
    var context = InAppNotificationRenderingExample.setRenderingContext(
      "Alex Morgan",
      "APT-2026-1042",
      "22 December 2026",
      "10:30",
      false,
      "Helsinki Medical Centre"
    );

    try (var renderer = createRenderer()) {
      String details = InAppNotificationRenderingExample.renderDetails(renderer, context);

      assertAll(
        () -> assertTrue(
          details.contains("Location details will be shared separately."),
          details
        ),
        () -> assertFalse(details.contains("Location: Helsinki Medical Centre"), details)
      );
    }
  }


  @Test
  void shouldRejectNullInterpolatedValue() {
    Map<String, Object> values = new HashMap<>();
    values.put("recipientName", null);

    var context = new org.xplore.bluesky.poc.notification.rendering.RenderingContext(values);

    try (var renderer = createRenderer()) {
      IllegalArgumentException exception = assertThrows(
        IllegalArgumentException.class,
        () -> renderer.renderPlainText("Hello ${recipientName}", context)
      );

      assertEquals("Template expression evaluated to null", exception.getMessage());
    }
  }

  @Test
  void shouldRejectInvalidExpressionSyntax() {
    var context = new org.xplore.bluesky.poc.notification.rendering.RenderingContext(
      Map.of("value", "test")
    );

    try (var renderer = createRenderer()) {
      ExpressionValidationException exception = assertThrows(
        ExpressionValidationException.class,
        () -> renderer.renderPlainText("${value + }", context)
      );

      assertEquals("JEXL_SYNTAX_INVALID", exception.code());
    }
  }

  @Test
  void shouldRejectUnsafeHtmlUrlAttribute() {
    var context = new org.xplore.bluesky.poc.notification.rendering.RenderingContext(
      Map.of("target", "javascript:alert(1)")
    );

    try (var renderer = createRenderer()) {
      IllegalArgumentException exception = assertThrows(
        IllegalArgumentException.class,
        () -> renderer.renderHtml("<a href=\"${target}\">Open</a>", context)
      );

      assertEquals("URL scheme is not permitted", exception.getMessage());
    }
  }

  @Test
  void shouldEnforceRenderedOutputLengthBoundary() {
    var config = new ResourceControlConfig(
      4096,
      50,
      4096,
      8,
      100,
      5,
      Duration.ofMillis(250)
    );

    var context = new org.xplore.bluesky.poc.notification.rendering.RenderingContext(
      Map.of("value", "test"),
      config
    );

    try (var renderer = new ExpressionTemplateRenderer(
      RestrictedJexlEngine.create(),
      config
    )) {
      assertEquals("12345", renderer.renderPlainText("12345", context));

      assertThrows(
        RenderedOutputLimitException.class,
        () -> renderer.renderPlainText("123456", context)
      );
    }
  }

  private ExpressionTemplateRenderer createRenderer() {
    return new ExpressionTemplateRenderer(RestrictedJexlEngine.create());
  }
}
