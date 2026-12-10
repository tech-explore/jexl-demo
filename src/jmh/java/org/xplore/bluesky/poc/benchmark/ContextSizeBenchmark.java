package org.xplore.bluesky.poc.benchmark;

/**
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 30/11/2026(Monday) 14:21
 */

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.apache.commons.jexl3.JexlContext;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.JexlExpression;
import org.apache.commons.jexl3.MapContext;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Mode;

import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;
import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;

@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 8, time = 1)
@Fork(2)
public class ContextSizeBenchmark {

  private static final String EXPRESSION = "value + adjustment";

  private JexlEngine jexlEngine;
  private JexlExpression compiledExpression;

  private Map<String, Object> smallValues;
  private Map<String, Object> mediumValues;
  private Map<String, Object> largeValues;

  private JexlContext smallJexlContext;
  private JexlContext mediumJexlContext;
  private JexlContext largeJexlContext;

  @Setup(Level.Trial)
  public void setUp() {
    jexlEngine = RestrictedJexlEngine.create();
    compiledExpression = jexlEngine.createExpression(EXPRESSION);

    smallValues = createValues(2);
    mediumValues = createValues(20);
    largeValues = createValues(50);

    smallJexlContext = createJexlContext(smallValues);
    mediumJexlContext = createJexlContext(mediumValues);
    largeJexlContext = createJexlContext(largeValues);
  }

  @Benchmark
  public RenderingContext constructSmallRenderingContext() {
    return new RenderingContext(smallValues, ResourceControlConfig.DEFAULT);
  }

  @Benchmark
  public RenderingContext constructMediumRenderingContext() {
    return new RenderingContext(mediumValues, ResourceControlConfig.DEFAULT);
  }

  @Benchmark
  public RenderingContext constructLargeRenderingContext() {
    return new RenderingContext(largeValues, ResourceControlConfig.DEFAULT);
  }

  @Benchmark
  public Object evaluateWithSmallContext() {
    return compiledExpression.evaluate(smallJexlContext);
  }

  @Benchmark
  public Object evaluateWithMediumContext() {
    return compiledExpression.evaluate(mediumJexlContext);
  }

  @Benchmark
  public Object evaluateWithLargeContext() {
    return compiledExpression.evaluate(largeJexlContext);
  }

  private Map<String, Object> createValues(int size) {
    Map<String, Object> values = new LinkedHashMap<>();

    values.put("value", 100.0);
    values.put("adjustment", 5.0);

    for (int index = 2; index < size; index++) {
      values.put("variable" + index, (double) index);
    }

    return values;
  }

  private JexlContext createJexlContext(Map<String, Object> values) {
    MapContext context = new MapContext();

    values.forEach(context::set);

    return context;
  }
}
