package org.xplore.bluesky.poc.benchmark;

/**
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 28/11/2026(Saturday) 00:12
 */

import java.util.Map;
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
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;
import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;

@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 8, time = 1)
@Fork(2)
public class CoreExpressionBenchmark {
  private static final String EXPRESSION =
    "value * 1.25 + adjustment";

  private JexlEngine engine;
  private ExpressionCompiler cachedCompiler;
  private ExpressionCompiler noCacheCompiler;
  private JexlExpression compiledExpression;
  private MapContext jexlContext;
  private Map<String, Object> contextValues;

  @Setup(Level.Trial)
  public void setUp() {
    engine = RestrictedJexlEngine.create();

    cachedCompiler = new ExpressionCompiler(
      engine,
      ResourceControlConfig.DEFAULT,
      256
    );

    noCacheCompiler = new ExpressionCompiler(
      engine,
      ResourceControlConfig.DEFAULT,
      0
    );

    compiledExpression = cachedCompiler.compile(EXPRESSION);

    jexlContext = new MapContext();
    jexlContext.set("value", 120.0);
    jexlContext.set("adjustment", 15.0);

    contextValues = Map.of(
      "value", 120.0,
      "adjustment", 15.0
    );
  }

  @Benchmark
  public JexlExpression rawJexlCompile() {
    return engine.createExpression(EXPRESSION);
  }

  @Benchmark
  public JexlExpression compilerCacheHit() {
    return cachedCompiler.compile(EXPRESSION);
  }

  @Benchmark
  public JexlExpression compilerCacheDisabledCompile() {
    return noCacheCompiler.compile(EXPRESSION);
  }

  @Benchmark
  public Object compiledExpressionEvaluation() {
    return compiledExpression.evaluate(jexlContext);
  }

  @Benchmark
  public Object compileAndEvaluateCacheHit() {
    return cachedCompiler.compile(EXPRESSION).evaluate(jexlContext);
  }

  @Benchmark
  public RenderingContext renderingContextConstruction() {
    return new RenderingContext(
      contextValues,
      ResourceControlConfig.DEFAULT
    );
  }
}
