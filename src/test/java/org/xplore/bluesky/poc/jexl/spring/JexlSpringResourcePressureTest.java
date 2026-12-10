package org.xplore.bluesky.poc.jexl.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.commons.jexl3.JexlBuilder;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.introspection.JexlPermissions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.xplore.bluesky.poc.jexl.resource.ExpressionExecutionRejectedException;
import org.xplore.bluesky.poc.jexl.resource.ExpressionExecutionTimeoutException;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;
import org.xplore.bluesky.poc.notification.rendering.ExpressionCompiler;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;

public class JexlSpringResourcePressureTest {
  private static final String BLOCKING_EXPRESSION = "${test:block()}";
  private static final RenderingContext EMPTY_CONTEXT = new RenderingContext(Map.of());

  private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
    .withUserConfiguration(JexlSpringConfiguration.class, TestEngineConfiguration.class);
  private ExecutorService caller;

  @BeforeEach
  void setUp() {
    BlockingFunctions.reset();
    caller = Executors.newSingleThreadExecutor();
  }

  @AfterEach
  void tearDown() {
    BlockingFunctions.release();
    caller.shutdownNow();
  }

  @Test
  void invalidExternallyBoundResourceLimitFailsContextStartup() {
    contextRunner
      .withPropertyValues("jexl.resource.max-concurrent-evaluations=0")
      .run(context -> {
        assertNotNull(context.getStartupFailure());
        assertTrue(hasCause(context.getStartupFailure(), IllegalArgumentException.class),
          "Startup failure should retain ResourceControlConfig validation cause");
      });
  }

  @Test
  void springManagedRendererRejectsExcessWorkAndRecoversAfterRelease() throws Exception {
    contextRunner
      .withPropertyValues(
        "jexl.resource.max-concurrent-evaluations=1",
        "jexl.resource.execution-timeout=5s")
      .run(context -> {
        assertNull(context.getStartupFailure());
        ExpressionTemplateRenderer renderer = context.getBean(ExpressionTemplateRenderer.class);
        Future<String> first = caller.submit(() -> renderer.render(BLOCKING_EXPRESSION, EMPTY_CONTEXT));

        assertTrue(BlockingFunctions.started().await(2, TimeUnit.SECONDS),
          "Spring-managed renderer did not start the controlled expression");
        assertThrows(ExpressionExecutionRejectedException.class,
          () -> renderer.render("${1 + 1}", EMPTY_CONTEXT));

        BlockingFunctions.release();
        try {
          assertEquals("released", first.get(2, TimeUnit.SECONDS));
        } catch (Exception exception) {
          throw new AssertionError("First Spring-managed evaluation did not recover", exception);
        }
        assertTrue(BlockingFunctions.exited().await(1, TimeUnit.SECONDS));
        assertEquals("2", renderer.render("${1 + 1}", EMPTY_CONTEXT));
      });
  }

  @Test
  void springManagedRendererTimesOutCooperativeWorkAndRecovers() {
    contextRunner
      .withPropertyValues(
        "jexl.resource.max-concurrent-evaluations=1",
        "jexl.resource.execution-timeout=100ms")
      .run(context -> {
        ExpressionTemplateRenderer renderer = context.getBean(ExpressionTemplateRenderer.class);
        assertThrows(ExpressionExecutionTimeoutException.class,
          () -> renderer.render(BLOCKING_EXPRESSION, EMPTY_CONTEXT));
        assertTrue(BlockingFunctions.interrupted().await(2, TimeUnit.SECONDS),
          "Timeout should interrupt cooperative work on the Spring-managed executor");
        assertTrue(BlockingFunctions.exited().await(2, TimeUnit.SECONDS),
          "Timed-out cooperative work should release its worker");
        assertEquals("2", renderer.render("${1 + 1}", EMPTY_CONTEXT));
      });
  }

  @Test
  void closingSpringContextInterruptsAndReleasesCooperativeInFlightWorker() throws Exception {
    AtomicReference<Future<String>> renderFuture = new AtomicReference<>();

    contextRunner
      .withPropertyValues(
        "jexl.resource.max-concurrent-evaluations=1",
        "jexl.resource.execution-timeout=5s")
      .run(context -> {
        ExpressionTemplateRenderer renderer = context.getBean(ExpressionTemplateRenderer.class);
        renderFuture.set(caller.submit(() -> renderer.render(BLOCKING_EXPRESSION, EMPTY_CONTEXT)));
        try {
          assertTrue(BlockingFunctions.started().await(2, TimeUnit.SECONDS),
            "Controlled evaluation did not start before context close");
        } catch (InterruptedException exception) {
          Thread.currentThread().interrupt();
          throw new AssertionError(exception);
        }
      });

    assertTrue(BlockingFunctions.interrupted().await(2, TimeUnit.SECONDS),
      "Spring destroy method did not interrupt the cooperative worker");
    assertTrue(BlockingFunctions.exited().await(2, TimeUnit.SECONDS),
      "Cooperative worker did not exit after context shutdown");
    assertEquals("interrupted", renderFuture.get().get(2, TimeUnit.SECONDS));
  }

  private static boolean hasCause(Throwable failure, Class<? extends Throwable> expected) {
    Throwable current = failure;
    while (current != null) {
      if (expected.isInstance(current)) return true;
      if (current.getCause() == current) break;
      current = current.getCause();
    }
    return false;
  }

  @Configuration(proxyBeanMethods = false)
  static class TestEngineConfiguration {
    @Bean
    @Primary
    ExpressionCompiler testExpressionCompiler(ResourceControlConfig resourceControlConfig) {
      JexlEngine testEngine = new JexlBuilder()
        // This deliberately permissive engine is test-only. The production
        // RestrictedJexlEngine remains deny-by-default and is not modified.
        .permissions(JexlPermissions.UNRESTRICTED)
        .namespaces(Map.of("test", new BlockingFunctions()))
        .strict(true)
        .silent(false)
        .create();
      return new ExpressionCompiler(testEngine, resourceControlConfig);
    }
  }

  public static final class BlockingFunctions {
    private static volatile CountDownLatch started = new CountDownLatch(1);
    private static volatile CountDownLatch release = new CountDownLatch(1);
    private static volatile CountDownLatch interrupted = new CountDownLatch(1);
    private static volatile CountDownLatch exited = new CountDownLatch(1);

    public BlockingFunctions() { }

    public String block() {
      started.countDown();
      try {
        if (release.await(10, TimeUnit.SECONDS)) return "released";
        return "released";
      } catch (InterruptedException exception) {
        interrupted.countDown();
        return "interrupted";
      } finally {
        exited.countDown();
      }
    }

    static CountDownLatch started() { return started; }
    static CountDownLatch interrupted() { return interrupted; }
    static CountDownLatch exited() { return exited; }
    static void release() { release.countDown(); }

    static void reset() {
      started = new CountDownLatch(1);
      release = new CountDownLatch(1);
      interrupted = new CountDownLatch(1);
      exited = new CountDownLatch(1);
    }
  }
}
