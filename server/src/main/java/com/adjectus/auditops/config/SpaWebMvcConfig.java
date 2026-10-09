package com.adjectus.auditops.config;

import java.io.IOException;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

@Configuration
public class SpaWebMvcConfig implements WebMvcConfigurer {

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry
        .addResourceHandler("/**")
        .addResourceLocations("classpath:/static/")
        .resourceChain(true)
        .addResolver(
            new PathResourceResolver() {
              @Override
              protected Resource getResource(String resourcePath, Resource location)
                  throws IOException {
                Resource requestedResource = location.createRelative(resourcePath);
                if (requestedResource.exists() && requestedResource.isReadable()) {
                  return requestedResource;
                }
                if (resourcePath.startsWith("api")
                    || resourcePath.startsWith("v3/api-docs")
                    || resourcePath.startsWith("swagger-ui")
                    || resourcePath.startsWith("actuator")) {
                  return null;
                }
                Resource indexResource = location.createRelative("index.html");
                if (indexResource.exists() && indexResource.isReadable()) {
                  return indexResource;
                }
                return null;
              }
            });
  }
}
