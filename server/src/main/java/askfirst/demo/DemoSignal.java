package askfirst.demo;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Lets the switch on the demo page stand in for a browser with Global Privacy Control. Browsers don't
 * let a page set the real header, Sec-GPC, so the page sends Demo-GPC and this turns it into the real
 * one. The rest of the server only knows Sec-GPC.
 */
@Component
public class DemoSignal extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String demo = request.getHeader("Demo-GPC");
        chain.doFilter(demo == null ? request : new HttpServletRequestWrapper(request) {
            @Override
            public String getHeader(String name) {
                return name.equalsIgnoreCase("Sec-GPC") ? demo : super.getHeader(name);
            }
        }, response);
    }
}
