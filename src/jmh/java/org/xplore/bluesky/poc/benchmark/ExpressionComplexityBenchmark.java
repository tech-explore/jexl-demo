package org.xplore.bluesky.poc.benchmark;

/**
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 30/11/2026(Monday) 14:05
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

/**
 * Measures expression compilation and evaluation costs
 * across different expression complexity levels.
 */
@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 8, time = 1)
@Fork(2)
public class ExpressionComplexityBenchmark {
  private static final String SIMPLE_EXPRESSION =
    "value * 1.25 + adjustment";

  private static final String NESTED_EXPRESSION =
    "((value + adjustment) * factor - offset) / divisor";

  private static final String CONDITIONAL_EXPRESSION =
    "value > threshold ? value * multiplier : value + adjustment";

  private JexlEngine engine;
  private ExpressionCompiler noCacheCompiler;

  private JexlExpression simpleExpression;
  private JexlExpression nestedExpression;
  private JexlExpression conditionalExpression;

  private MapContext trueBranchContext;
  private MapContext falseBranchContext;

  @Setup(Level.Trial)
  public void setUp() {
    engine = RestrictedJexlEngine.create();

    noCacheCompiler = new ExpressionCompiler(
      engine,
      ResourceControlConfig.DEFAULT,
      0
    );

    simpleExpression = noCacheCompiler.compile(SIMPLE_EXPRESSION);
    nestedExpression = noCacheCompiler.compile(NESTED_EXPRESSION);
    conditionalExpression = noCacheCompiler.compile(CONDITIONAL_EXPRESSION);

    trueBranchContext = createContext(120.0);
    falseBranchContext = createContext(80.0);
  }

  private MapContext createContext(double value) {
    MapContext context = new MapContext();
    context.set("value", value);
    context.set("adjustment", 15.0);
    context.set("factor", 2.0);
    context.set("offset", 10.0);
    context.set("divisor", 5.0);
    context.set("threshold", 100.0);
    context.set("multiplier", 1.5);
    return context;
  }

  @Benchmark
  public JexlExpression compileSimpleExpression() {
    return noCacheCompiler.compile(SIMPLE_EXPRESSION);
  }

  @Benchmark
  public JexlExpression compileNestedExpression() {
    return noCacheCompiler.compile(NESTED_EXPRESSION);
  }

  @Benchmark
  public JexlExpression compileConditionalExpression() {
    return noCacheCompiler.compile(CONDITIONAL_EXPRESSION);
  }

  @Benchmark
  public Object evaluateSimpleExpression() {
    return simpleExpression.evaluate(trueBranchContext);
  }

  @Benchmark
  public Object evaluateNestedExpression() {
    return nestedExpression.evaluate(trueBranchContext);
  }

  @Benchmark
  public Object evaluateConditionalTrueBranch() {
    return conditionalExpression.evaluate(trueBranchContext);
  }

  @Benchmark
  public Object evaluateConditionalFalseBranch() {
    return conditionalExpression.evaluate(falseBranchContext);
  }
}
