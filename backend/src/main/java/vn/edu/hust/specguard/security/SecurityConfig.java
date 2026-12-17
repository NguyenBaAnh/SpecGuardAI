package vn.edu.hust.specguard.security;
import java.util.*;
import java.io.IOException;
import java.time.Duration;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.edu.hust.specguard.api.*;
import vn.edu.hust.specguard.infrastructure.Database;
@Configuration
public class SecurityConfig {
    private static final Set<String> THROTTLED_AUTH_PATHS=Set.of(
        "/api/v1/auth/login","/api/v1/auth/register",
        "/api/v1/auth/forgot-password","/api/v1/auth/reset-password");
    // A conservative shared ceiling behind a reverse proxy; nginx also limits client IPs.
    private final AuthRateLimiter authLimiter=new AuthRateLimiter(30,Duration.ofMinutes(1),4096);
    @Bean PasswordEncoder passwordEncoder(){
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }
    @Bean CorsConfigurationSource corsConfigurationSource(@Value("${specguard.origins}") String origins){
        var c=new CorsConfiguration();
        c.setAllowedOrigins(Arrays.stream(origins.split(",")).map(String::trim).filter(s->!s.isBlank()).toList());
        c.setAllowedMethods(List.of("GET","POST","PATCH","PUT","DELETE","OPTIONS"));
        c.setAllowedHeaders(List.of("Authorization","Content-Type","If-Match","X-CSRF-Token"));
        c.setExposedHeaders(List.of("ETag","Location","Content-Disposition"));
        c.setAllowCredentials(true);
        var source=new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**",c);
        return source;
    }
    @Bean SecurityFilterChain chain(HttpSecurity http,JwtService jwt,Database db,ObjectMapper mapper,@org.springframework.beans.factory.annotation.Qualifier("corsConfigurationSource") CorsConfigurationSource cors)throws Exception{
        return http.csrf(AbstractHttpConfigurer::disable).cors(c->c.configurationSource(cors)).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).formLogin(AbstractHttpConfigurer::disable).httpBasic(AbstractHttpConfigurer::disable).logout(AbstractHttpConfigurer::disable)
        .exceptionHandling(e->e.authenticationEntryPoint((req,res,ex)->problem(res,mapper,401,"UNAUTHENTICATED")).accessDeniedHandler((req,res,ex)->problem(res,mapper,403,"FORBIDDEN")))
        .authorizeHttpRequests(a->a.requestMatchers(HttpMethod.OPTIONS,"/**").permitAll().requestMatchers("/health","/api/v1/auth/register","/api/v1/auth/login","/api/v1/auth/refresh","/api/v1/auth/logout","/api/v1/auth/forgot-password","/api/v1/auth/reset-password").permitAll().anyRequest().authenticated())
        .addFilterBefore(new OncePerRequestFilter(){
            @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)throws ServletException,IOException{
                String path=req.getRequestURI().substring(req.getContextPath().length());
                if("POST".equals(req.getMethod()) && THROTTLED_AUTH_PATHS.contains(path)
                        && !authLimiter.allow(req.getRemoteAddr()+":"+path)){
                    res.setHeader("Retry-After","60");
                    res.setHeader("Cache-Control","no-store");
                    problem(res,mapper,429,"RATE_LIMITED");
                    return;
                }
                String h=req.getHeader("Authorization");if(h!=null){
                    try{
                        if(h.length()>4096||!h.startsWith("Bearer "))throw ApiException.unauthorized();var claims=jwt.verify(h.substring(7));if(db.count("select count(*) from refresh_sessions s join users u on u.id=s.user_id where s.id=? and u.id=? and s.revoked_at is null and s.expires_at>now() and u.status='ACTIVE'",claims.session(),claims.user())!=1)throw ApiException.unauthorized();SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(claims.user().toString(),null,List.of()));
                    }
                    catch(ApiException ex){
                        problem(res,mapper,401,"UNAUTHENTICATED");return;
                    }
                }
                chain.doFilter(req,res);
            }
        }
        ,UsernamePasswordAuthenticationFilter.class).build();
    }
    private static void problem(HttpServletResponse r,ObjectMapper m,int status,String code)throws IOException{
        r.setStatus(status);
        r.setContentType("application/problem+json");
        r.setHeader("Cache-Control","no-store");
        m.writeValue(r.getOutputStream(),ApiErrors.body(status,code,"Access denied"));
    }
}
