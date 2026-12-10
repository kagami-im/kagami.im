package im.kagami.security.ratelimit;

import im.kagami.security.ratelimit.annotation.RateLimit;
import im.kagami.security.ratelimit.backend.LocalBucketProvider;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitInterceptorTest {

    @Test
    void separatesBucketsByHttpMethodOnSameRoutePattern() throws Exception {
        RateLimitInterceptor interceptor = new RateLimitInterceptor(new LocalBucketProvider(), new ObjectMapper());
        SampleController controller = new SampleController();
        HandlerMethod getHandler = new HandlerMethod(controller, SampleController.class.getDeclaredMethod("read"));
        HandlerMethod postHandler = new HandlerMethod(controller, SampleController.class.getDeclaredMethod("write"));

        MockHttpServletRequest postReq1 = request("POST", "/api/posts/{id}/comments", "203.0.113.10");
        MockHttpServletResponse postRes1 = new MockHttpServletResponse();
        assertThat(interceptor.preHandle(postReq1, postRes1, postHandler)).isTrue();

        // Second POST exceeds capacity = 1 -> 429 with Retry-After
        MockHttpServletRequest postReq2 = request("POST", "/api/posts/{id}/comments", "203.0.113.10");
        MockHttpServletResponse postRes2 = new MockHttpServletResponse();
        assertThat(interceptor.preHandle(postReq2, postRes2, postHandler)).isFalse();
        assertThat(postRes2.getStatus()).isEqualTo(429);
        assertThat(postRes2.getHeader("Retry-After")).isNotBlank();

        // GET on the exact same route and IP still has its own bucket (capacity = 2)
        MockHttpServletRequest getReq1 = request("GET", "/api/posts/{id}/comments", "203.0.113.10");
        MockHttpServletResponse getRes1 = new MockHttpServletResponse();
        assertThat(interceptor.preHandle(getReq1, getRes1, getHandler)).isTrue();

        MockHttpServletRequest getReq2 = request("GET", "/api/posts/{id}/comments", "203.0.113.10");
        MockHttpServletResponse getRes2 = new MockHttpServletResponse();
        assertThat(interceptor.preHandle(getReq2, getRes2, getHandler)).isTrue();
    }

    private static MockHttpServletRequest request(String method, String pattern, String ip) {
        MockHttpServletRequest req = new MockHttpServletRequest(method, pattern);
        req.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, pattern);
        req.setRemoteAddr(ip);
        return req;
    }

    static class SampleController {

        @RateLimit(capacity = 2, duration = 1)
        void read() {
        }

        @RateLimit(capacity = 1, duration = 1)
        void write() {
        }
    }
}
