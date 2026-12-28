package site.govana.vyzedesk.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/health", "/css/**", "/js/**", "/images/**").permitAll()
                .requestMatchers("/h2-console/**").permitAll()
                .requestMatchers("/analytics/**", "/api/analytics/**", "/rules/**").hasRole("MANAGER")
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
                .anyRequest().authenticated()
            )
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
            .csrf(csrf -> csrf
                .ignoringRequestMatchers("/h2-console/**")
            )
            .headers(headers -> headers
                .frameOptions(frame -> frame.sameOrigin())
            );
        return http.build();
    }
}
