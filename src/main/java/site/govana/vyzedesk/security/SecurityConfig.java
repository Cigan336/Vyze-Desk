package site.govana.vyzedesk.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final Environment environment;

    public SecurityConfig(Environment environment) {
        this.environment = environment;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        boolean isDev = environment.acceptsProfiles(Profiles.of("dev"));

        http
            .authorizeHttpRequests(auth -> {
                auth.requestMatchers("/login", "/health", "/css/**", "/js/**", "/images/**").permitAll();
                if (isDev) {
                    auth.requestMatchers("/h2-console/**").hasRole("MANAGER");
                } else {
                    auth.requestMatchers("/h2-console/**").denyAll();
                }
                auth.requestMatchers("/analytics/**", "/api/analytics/**", "/rules/**").hasRole("MANAGER")
                    .requestMatchers(HttpMethod.GET, "/tickets/new").hasRole("EMPLOYEE")
                    .requestMatchers(HttpMethod.POST, "/tickets").hasRole("EMPLOYEE")
                    .requestMatchers("/tickets/*/take", "/tickets/*/comment", "/tickets/*/escalate", "/tickets/*/resolve", "/tickets/*/wait-user")
                        .hasAnyRole("MANAGER", "ENGINEER_L2", "ENGINEER_L3")
                    .requestMatchers("/tickets/*/csat").hasRole("EMPLOYEE")
                    .requestMatchers(HttpMethod.POST, "/kb", "/kb/from-ticket/**")
                        .hasAnyRole("MANAGER", "ENGINEER_L2", "ENGINEER_L3")
                    .requestMatchers("/cmdb/**")
                        .hasAnyRole("MANAGER", "ENGINEER_L2", "ENGINEER_L3")
                    .requestMatchers("/telegram-sim/**")
                        .hasAnyRole("MANAGER", "ENGINEER_L2", "ENGINEER_L3")
                    .requestMatchers("/settings/team/**").hasRole("MANAGER")
                    .anyRequest().authenticated();
            })
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/tickets", true)
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .permitAll()
            )
            .csrf(csrf -> {
                if (isDev) {
                    csrf.ignoringRequestMatchers("/h2-console/**");
                }
            })
            .headers(headers -> headers
                .frameOptions(frame -> {
                    if (isDev) {
                        frame.sameOrigin();
                    } else {
                        frame.deny();
                    }
                })
                .referrerPolicy(ref -> ref.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                        "default-src 'self'; script-src 'self' 'unsafe-inline' https://unpkg.com https://cdn.jsdelivr.net; " +
                        "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com; " +
                        "img-src 'self' data: blob:; connect-src 'self'; frame-ancestors 'self'"))
                .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy", "camera=(), microphone=(), geolocation=()"))
            );
        return http.build();
    }
}
