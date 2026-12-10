package org.xplore.bluesky.poc.jexl.spring;

/**
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 26/11/2026(Thursday) 23:27
 */

import java.time.Duration;

import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;

/**
 * External configuration adapter for JEXL resource-control settings.
 *
 * <p>ResourceControlConfig remains the immutable source of truth used by
 * the core JEXL components. This class only supports Spring Boot binding.</p>
 */
@Getter
@Setter
//@Data
@NoArgsConstructor
@ConfigurationProperties(prefix = "jexl.resource")
public class JexlResourceProperties {
  private int maxExpressionLength = 4_096;
  private int maxContextVariables = 50;
  private int maxContextStringLength = 4_096;
  private int maxContextNestingDepth = 8;
  private int maxCollectionEntries = 100;
  private int maxExpressionNestingDepth = 16;
  private int maxExpressionTokens = 256;
  private int maxExpressionOperators = 64;
  private int maxRenderedOutputLength = 16_384;
  private Duration executionTimeout = Duration.ofMillis(250);
  private int maxConcurrentEvaluations = 4;
  private int maxTemplateIterations = 1_000;

  /**
   * Creates the immutable core configuration.
   *
   * @return validated resource-control configuration
   */
  public ResourceControlConfig toResourceControlConfig() {
    return new ResourceControlConfig(
      maxExpressionLength,
      maxContextVariables,
      maxContextStringLength,
      maxContextNestingDepth,
      maxCollectionEntries,
      maxExpressionNestingDepth,
      maxExpressionTokens,
      maxExpressionOperators,
      maxRenderedOutputLength,
      executionTimeout,
      maxConcurrentEvaluations,
      maxTemplateIterations);
  }
}