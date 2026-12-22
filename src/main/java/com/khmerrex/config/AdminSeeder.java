// package com.khmerrex.config;

// import org.springframework.boot.CommandLineRunner;
// import org.springframework.security.crypto.password.PasswordEncoder;
// import org.springframework.stereotype.Component;

// import com.khmerrex.entity.AdminUser;
// import com.khmerrex.repository.AdminUserRepository;

// import lombok.RequiredArgsConstructor;

// @Component
// @RequiredArgsConstructor
// public class AdminSeeder implements CommandLineRunner {

//     private final AdminUserRepository repo;
//     private final PasswordEncoder encoder;

//     @Override
//     public void run(String... args) {
//         // Idempotent: create if missing, otherwise re-hash the password so the
//         // known credentials (admin / admin123) always work in dev.
//         AdminUser admin = repo.findByUsername("admin")
//                 .orElseGet(() -> AdminUser.builder()
//                         .username("admin")
//                         .fullName("System Administrator")
//                         .role("ADMIN")
//                         .enabled(true)
//                         .build());

//         admin.setPassword(encoder.encode("admin123"));
//         admin.setEnabled(true);
//         repo.save(admin);

//         System.out.println(">>> Admin user ready: admin / admin123");
//     }
// }


package com.khmerrex.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.khmerrex.entity.AdminUser;
import com.khmerrex.repository.AdminUserRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class AdminSeeder implements CommandLineRunner {

    private final AdminUserRepository repo;
    private final PasswordEncoder encoder;

    @Override
    public void run(String... args) {
        AdminUser admin = repo.findByUsername("admin")
                .orElseGet(() -> AdminUser.builder()
                        .username("admin")
                        .fullName("System Administrator")
                        .role("ADMIN")
                        .enabled(true)
                        .build());

        admin.setPassword(encoder.encode("123123"));
        admin.setRole("ADMIN");
        admin.setEnabled(true);
        repo.save(admin);

        System.out.println(">>> Admin user ready: admin / admin123");
    }
}