// package com.khmerrex.security;

// import com.khmerrex.entity.User;
// import com.khmerrex.repository.UserRepository;
// import lombok.RequiredArgsConstructor;
// import org.springframework.security.core.authority.SimpleGrantedAuthority;
// import org.springframework.security.core.userdetails.*;
// import org.springframework.stereotype.Service;

// import java.util.List;

// @Service
// @RequiredArgsConstructor
// public class CustomUserDetailsService implements UserDetailsService {

//     private final UserRepository userRepository;

//     @Override
//     public UserDetails loadUserByUsername(String input) throws UsernameNotFoundException {
//         User u = userRepository.findByUsername(input)
//                 .or(() -> userRepository.findByPhoneNumber(input))
//                 .orElseThrow(() -> new UsernameNotFoundException("User not found: " + input));

//         return org.springframework.security.core.userdetails.User.builder()
//                 .username(u.getUsername())
//                 .password(u.getPassword())
//                 .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
//                 .accountLocked(u.getLockUntil() != null && u.getLockUntil().isAfter(java.time.Instant.now()))
//                 .disabled(!u.isEnabled() || "SUSPENDED".equalsIgnoreCase(u.getStatus()))
//                 .build();
//     }
// }

package com.khmerrex.security;

import java.time.Instant;
import java.util.List;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.khmerrex.entity.User;
import com.khmerrex.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String input) throws UsernameNotFoundException {
        User u = userRepository.findByUsername(input)
                .or(() -> userRepository.findByPhoneNumber(input))
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + input));

        boolean locked = u.getLockUntil() != null && u.getLockUntil().isAfter(Instant.now());
        boolean disabled = !u.isEnabled() || "SUSPENDED".equalsIgnoreCase(u.getStatus());

        return org.springframework.security.core.userdetails.User.builder()
                .username(u.getUsername())
                .password(u.getPassword())
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .accountLocked(locked)
                .disabled(disabled)
                .build();
    }
}