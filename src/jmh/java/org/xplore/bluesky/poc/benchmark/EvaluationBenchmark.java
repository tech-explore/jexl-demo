package org.xplore.bluesky.poc.benchmark;

/**
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * JEXL-007.4.2.4 - Evaluation Benchmark
 * Created at: 30/11/2026(Monday) 23:33
 */

import java.util.concurrent.TimeUnit;

import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.JexlExpression;
import org.apache.commons.jexl3.MapContext;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;
import org.xplore.bluesky.poc.notification.rendering.ExpressionCompiler;
import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;

@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 8, time = 1)
@Fork(2)
public class EvaluationBenchmark {

  private static final String SIMPLE_EXPRESSION =
    "value * 1.25 + adjustment";

  private static final String NESTED_EXPRESSION =
    "((value + adjustment) * factor - offset) / divisor";

  private static final String CONDITIONAL_EXPRESSION =
    "value > threshold ? value * multiplier : value + adjustment";

  private JexlExpression simpleExpression;
  private JexlExpression nestedExpression;
  private JexlExpression conditionalExpression;

  private MapContext simpleContext;
  private MapContext nestedContext;
  private MapContext conditionalTrueContext;
  private MapContext conditionalFalseContext;

  @Setup(Level.Trial)
  public void setUp() {
    JexlEngine engine = RestrictedJexlEngine.create();

    ExpressionCompiler compiler = new ExpressionCompiler(
      engine,
      ResourceControlConfig.DEFAULT,
      256
    );

    simpleExpression = compiler.compile(SIMPLE_EXPRESSION);
    nestedExpression = compiler.compile(NESTED_EXPRESSION);
    conditionalExpression = compiler.compile(CONDITIONAL_EXPRESSION);

    simpleContext = new MapContext();
    simpleContext.set("value", 120.0);
    simpleContext.set("adjustment", 15.0);

    nestedContext = new MapContext();
    nestedContext.set("value", 120.0);
    nestedContext.set("adjustment", 15.0);
    nestedContext.set("factor", 2.0);
    nestedContext.set("offset", 10.0);
    nestedContext.set("divisor", 5.0);

    conditionalTrueContext = new MapContext();
    conditionalTrueContext.set("value", 120.0);
    conditionalTrueContext.set("threshold", 100.0);
    conditionalTrueContext.set("multiplier", 1.5);
    conditionalTrueContext.set("adjustment", 15.0);

    conditionalFalseContext = new MapContext();
    conditionalFalseContext.set("value", 80.0);
    conditionalFalseContext.set("threshold", 100.0);
    conditionalFalseContext.set("multiplier", 1.5);
    conditionalFalseContext.set("adjustment", 15.0);
  }

  @Benchmark
  public Object evaluateSimpleExpression() {
    return simpleExpression.evaluate(simpleContext);
  }

  @Benchmark
  public Object evaluateNestedExpression() {
    return nestedExpression.evaluate(nestedContext);
  }

  @Benchmark
  public Object evaluateConditionalTrueBranch() {
    return conditionalExpression.evaluate(conditionalTrueContext);
  }

  @Benchmark
  public Object evaluateConditionalFalseBranch() {
    return conditionalExpression.evaluate(conditionalFalseContext);
  }
}
