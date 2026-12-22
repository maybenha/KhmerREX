// package com.khmerrex.security;

// import com.khmerrex.entity.AdminUser;
// import com.khmerrex.repository.AdminUserRepository;
// import lombok.RequiredArgsConstructor;
// import org.springframework.security.core.authority.SimpleGrantedAuthority;
// import org.springframework.security.core.userdetails.User;
// import org.springframework.security.core.userdetails.UserDetails;
// import org.springframework.security.core.userdetails.UserDetailsService;
// import org.springframework.security.core.userdetails.UsernameNotFoundException;
// import org.springframework.stereotype.Service;

// import java.util.Collections;

// @Service
// @RequiredArgsConstructor
// public class CustomAdminDetailsService implements UserDetailsService {

//     private final AdminUserRepository adminUserRepository;

//     @Override
//     public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
//         AdminUser admin = adminUserRepository.findByUsername(username)
//                 .orElseThrow(() -> new UsernameNotFoundException("Admin not found: " + username));

//         return new User(
//                 admin.getUsername(),
//                 admin.getPassword(),
//                 // The critical part: give it ROLE_ADMIN authority
//                 Collections.singletonList(new SimpleGrantedAuthority("ROLE_ADMIN"))
//         );
//     }
// }


package com.khmerrex.security;

import java.util.List;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.khmerrex.entity.AdminUser;
import com.khmerrex.repository.AdminUserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CustomAdminDetailsService implements UserDetailsService {

    private final AdminUserRepository adminUserRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        AdminUser admin = adminUserRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Admin not found: " + username));

        // Builder form so `enabled` is actually honored (the 3-arg User ctor ignores it).
        return User.withUsername(admin.getUsername())
                .password(admin.getPassword())
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .disabled(!admin.isEnabled())
                .build();
    }
}