/*
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 16/12/2026 (Wednesday) 13:33
 */
package org.xplore.bluesky.poc.jexl.examples;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.MapContext;
import org.junit.jupiter.api.Test;
import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;

class ExpressionEvaluationExampleTest {

  @Test
  void evaluatesArithmeticExpression() {
    JexlEngine engine = RestrictedJexlEngine.create();
    MapContext context = new MapContext();

    context.set("unitPrice", 25);
    context.set("quantity", 4);

    Object result = engine.createExpression("unitPrice * quantity")
      .evaluate(context);

    assertEquals(100, result);
  }

  @Test
  void evaluatesComparisonExpression() {
    JexlEngine engine = RestrictedJexlEngine.create();
    MapContext context = new MapContext();

    context.set("age", 25);
    context.set("minimumAge", 18);

    Object result = engine.createExpression("age >= minimumAge")
      .evaluate(context);

    assertEquals(true, result);
  }

  @Test
  void evaluatesConditionalExpression() {
    JexlEngine engine = RestrictedJexlEngine.create();
    MapContext context = new MapContext();

    context.set("orderTotal", 250);
    context.set("freeShippingThreshold", 200);

    Object result = engine.createExpression(
        "orderTotal >= freeShippingThreshold ? 'FREE' : 'CHARGED'")
      .evaluate(context);

    assertEquals("FREE", result);
  }

  @Test
  void evaluatesStringComposition() {
    JexlEngine engine = RestrictedJexlEngine.create();
    MapContext context = new MapContext();

    context.set("firstName", "Alex");
    context.set("lastName", "Morgan");

    Object result = engine.createExpression(
        "firstName + ' ' + lastName")
      .evaluate(context);

    assertEquals("Alex Morgan", result);
  }

  @Test
  void evaluatesCombinedBusinessRule() {
    JexlEngine engine = RestrictedJexlEngine.create();
    MapContext context = new MapContext();

    context.set("accountActive", true);
    context.set("creditLimit", 5000);
    context.set("requestedAmount", 3500);

    Object result = engine.createExpression(
        "accountActive && requestedAmount <= creditLimit")
      .evaluate(context);

    assertTrue((Boolean) result);
  }

  @Test
  void evaluatesFalseBusinessRule() {
    JexlEngine engine = RestrictedJexlEngine.create();
    MapContext context = new MapContext();

    context.set("accountActive", false);
    context.set("creditLimit", 5000);
    context.set("requestedAmount", 3500);

    Object result = engine.createExpression(
        "accountActive && requestedAmount <= creditLimit")
      .evaluate(context);

    assertFalse((Boolean) result);
  }
}
