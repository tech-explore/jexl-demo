package org.xplore.bluesky.poc.jexl.spring;

/**
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 26/11/2026(Thursday) 23:26
 */

import org.apache.commons.jexl3.JexlEngine;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;
import org.xplore.bluesky.poc.notification.rendering.ExpressionCompiler;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;

/**
 * Spring integration for the standalone JEXL rendering components.
 *
 * <p>The core JEXL implementation remains independent of Spring.
 * This configuration provides singleton infrastructure beans.</p>
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JexlResourceProperties.class)
public class JexlSpringConfiguration {

  @Bean
  public ResourceControlConfig resourceControlConfig(
    JexlResourceProperties properties) {
    return properties.toResourceControlConfig();
  }

  @Bean
  public JexlEngine jexlEngine() {
    return RestrictedJexlEngine.create();
  }

  @Bean
  public ExpressionCompiler expressionCompiler(
    JexlEngine jexlEngine,
    ResourceControlConfig resourceControlConfig) {
    return new ExpressionCompiler(jexlEngine, resourceControlConfig);
  }

  /**
   * The renderer owns its bounded execution resource and closes it
   * through its AutoCloseable lifecycle.
   */
  @Bean(destroyMethod = "close")
  public ExpressionTemplateRenderer expressionTemplateRenderer(
    ExpressionCompiler expressionCompiler,
    ResourceControlConfig resourceControlConfig) {
    return new ExpressionTemplateRenderer(
      expressionCompiler,
      resourceControlConfig);
  }
}