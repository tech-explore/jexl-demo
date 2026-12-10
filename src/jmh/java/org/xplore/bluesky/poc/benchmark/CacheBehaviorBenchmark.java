package org.xplore.bluesky.poc.benchmark;

/**
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 30/11/2026(Monday) 23:22
 */

import java.util.concurrent.TimeUnit;

import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.JexlExpression;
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
public class CacheBehaviorBenchmark {

  private static final String HOT_EXPRESSION =
    "value * 1.25 + adjustment";

  private static final int SMALL_CACHE_CAPACITY = 16;
  private static final int LARGE_CACHE_CAPACITY = 128;

  private JexlEngine engine;

  private ExpressionCompiler smallCacheCompiler;
  private ExpressionCompiler largeCacheCompiler;
  private ExpressionCompiler noCacheCompiler;

  private String[] smallCacheMissExpressions;
  private String[] largeCacheMissExpressions;

  private int smallCacheExpressionIndex;
  private int largeCacheExpressionIndex;

  @Setup(Level.Trial)
  public void setUp() {
    engine = RestrictedJexlEngine.create();

    smallCacheCompiler = new ExpressionCompiler(
      engine,
      ResourceControlConfig.DEFAULT,
      SMALL_CACHE_CAPACITY
    );

    largeCacheCompiler = new ExpressionCompiler(
      engine,
      ResourceControlConfig.DEFAULT,
      LARGE_CACHE_CAPACITY
    );

    noCacheCompiler = new ExpressionCompiler(
      engine,
      ResourceControlConfig.DEFAULT,
      0
    );

    smallCacheMissExpressions = createExpressions(
      SMALL_CACHE_CAPACITY * 2
    );

    largeCacheMissExpressions = createExpressions(
      LARGE_CACHE_CAPACITY * 2
    );

    smallCacheCompiler.compile(HOT_EXPRESSION);
    largeCacheCompiler.compile(HOT_EXPRESSION);

    smallCacheExpressionIndex = 0;
    largeCacheExpressionIndex = 0;
  }

  @Benchmark
  public JexlExpression compileWithSmallCacheHit() {
    return smallCacheCompiler.compile(HOT_EXPRESSION);
  }

  @Benchmark
  public JexlExpression compileWithLargeCacheHit() {
    return largeCacheCompiler.compile(HOT_EXPRESSION);
  }

  @Benchmark
  public JexlExpression compileWithSmallCacheMiss() {
    String expression = nextSmallCacheMissExpression();

    return smallCacheCompiler.compile(expression);
  }

  @Benchmark
  public JexlExpression compileWithLargeCacheMiss() {
    String expression = nextLargeCacheMissExpression();

    return largeCacheCompiler.compile(expression);
  }

  @Benchmark
  public JexlExpression compileWithoutCache() {
    return noCacheCompiler.compile(HOT_EXPRESSION);
  }

  private String[] createExpressions(int count) {
    String[] expressions = new String[count];

    for (int index = 0; index < count; index++) {
      expressions[index] = "value + " + index;
    }

    return expressions;
  }

  private String nextSmallCacheMissExpression() {
    String expression =
      smallCacheMissExpressions[smallCacheExpressionIndex];

    smallCacheExpressionIndex =
      (smallCacheExpressionIndex + 1)
        % smallCacheMissExpressions.length;

    return expression;
  }

  private String nextLargeCacheMissExpression() {
    String expression =
      largeCacheMissExpressions[largeCacheExpressionIndex];

    largeCacheExpressionIndex =
      (largeCacheExpressionIndex + 1)
        % largeCacheMissExpressions.length;

    return expression;
  }
}
