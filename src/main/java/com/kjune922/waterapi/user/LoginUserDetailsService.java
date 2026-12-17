package com.kjune922.waterapi.user;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로그인할 때 스프링 시큐리티가 호출한다.
 * 아이디로 사용자를 찾아서 넘겨주면, 비밀번호 비교는 스프링 시큐리티가 한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LoginUserDetailsService implements UserDetailsService {

    private final AppUserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username) {
        return userRepository.findByUsername(username)
                .map(LoginUser::new)
                // 아이디가 없는지 비밀번호가 틀렸는지 화면에서는 구분하지 않는다 (아이디 추측 방지)
                .orElseThrow(() -> new UsernameNotFoundException("사용자를 찾을 수 없습니다."));
    }
}
