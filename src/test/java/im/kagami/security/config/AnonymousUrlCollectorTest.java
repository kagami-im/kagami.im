package im.kagami.security.config;

import im.kagami.security.annotation.AnonymousAccess;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.lang.reflect.Method;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AnonymousUrlCollectorTest {

    @Test
    void collectsExactHttpMethodsWithoutOpeningSiblingMethodsOnSamePath() throws Exception {
        RequestMappingHandlerMapping mapping = mock(RequestMappingHandlerMapping.class);
        SampleController controller = new SampleController();

        Method getComments = SampleController.class.getDeclaredMethod("listComments");
        Method postComment = SampleController.class.getDeclaredMethod("createComment");
        RequestMappingInfo.BuilderConfiguration config = new RequestMappingInfo.BuilderConfiguration();
        config.setPatternParser(new org.springframework.web.util.pattern.PathPatternParser());

        RequestMappingInfo getInfo = RequestMappingInfo.paths("/api/posts/{slugOrId}/comments")
                .methods(org.springframework.web.bind.annotation.RequestMethod.GET)
                .options(config)
                .build();
        RequestMappingInfo postInfo = RequestMappingInfo.paths("/api/posts/{slugOrId}/comments")
                .methods(org.springframework.web.bind.annotation.RequestMethod.POST)
                .options(config)
                .build();

        when(mapping.getHandlerMethods()).thenReturn(Map.of(
                getInfo, new HandlerMethod(controller, getComments),
                postInfo, new HandlerMethod(controller, postComment)));

        AnonymousUrlCollector collector = new AnonymousUrlCollector(mapping);
        collector.collect();

        assertThat(collector.getAnonymousEndpoints())
                .containsExactly(new AnonymousUrlCollector.AnonymousEndpoint(
                        HttpMethod.GET, "/api/posts/{slugOrId}/comments"));
    }

    @RestController
    @RequestMapping("/api")
    static class SampleController {

        @GetMapping("/posts/{slugOrId}/comments")
        @AnonymousAccess
        void listComments() {
        }

        @PostMapping("/posts/{slugOrId}/comments")
        void createComment() {
        }
    }
}
