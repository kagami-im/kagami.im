package im.kagami.security.config;

import im.kagami.security.annotation.AnonymousAccess;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpMethod;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.pattern.PathPattern;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Collects every {@code (HttpMethod, pattern)} pair annotated (at class or method level) with
 * {@link AnonymousAccess}, so the security filter chain can expose them as {@code permitAll()}
 * without a hardcoded whitelist and without accidentally opening sibling HTTP methods on the same
 * path.
 *
 * <p>Handler methods are only fully registered after the context refreshes, so the scan runs in a
 * {@link PostConstruct} hook once this bean and the {@link RequestMappingHandlerMapping} are ready.
 */
@Configuration
@RequiredArgsConstructor
public class AnonymousUrlCollector {

    public record AnonymousEndpoint(@Nullable HttpMethod method, String pattern) {
    }

    private final RequestMappingHandlerMapping handlerMapping;

    @Getter
    private List<AnonymousEndpoint> anonymousEndpoints = List.of();

    @PostConstruct
    public void collect() {
        anonymousEndpoints = handlerMapping.getHandlerMethods().entrySet().stream()
                .filter(entry -> isAnonymous(entry.getValue()))
                .flatMap(entry -> endpointsOf(entry.getKey()))
                .distinct()
                .toList();
    }

    private boolean isAnonymous(HandlerMethod method) {
        return AnnotatedElementUtils.isAnnotated(method.getBeanType(), AnonymousAccess.class)
                || method.hasMethodAnnotation(AnonymousAccess.class);
    }

    private Stream<AnonymousEndpoint> endpointsOf(RequestMappingInfo info) {
        var condition = info.getPathPatternsCondition();
        if (condition == null) {
            return Stream.empty();
        }
        Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
        return condition.getPatterns().stream()
                .map(PathPattern::getPatternString)
                .flatMap(pattern -> methods.isEmpty()
                        ? Stream.of(new AnonymousEndpoint(null, pattern))
                        : methods.stream().map(rm -> new AnonymousEndpoint(HttpMethod.valueOf(rm.name()), pattern)));
    }
}
