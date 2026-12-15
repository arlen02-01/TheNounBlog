package com.arlen.api_user.auth;

import com.arlen.api_user.auth.dto.request.SignInRequest;
import com.arlen.api_user.auth.dto.request.SignUpRequest;
import com.arlen.api_user.auth.dto.response.MeResponse;
import com.arlen.api_user.auth.dto.response.SignInResponse;
import com.arlen.api_user.auth.dto.response.SignUpResponse;
import com.arlen.persistence.entity.AuthIdentity;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final SecurityContextRepository securityContextRepository;

    @GetMapping
    public ResponseEntity<CsrfResponse> csrf(CsrfToken csrfToken){
        var body = new CsrfResponse(csrfToken.getToken(), csrfToken.getHeaderName());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore()) // 프론트가 임의로 저장하지 않게합니다.
                .body(body);
    }
    public record CsrfResponse(String token, String headerName) {}

    @PostMapping("/signup")
    public ResponseEntity<SignUpResponse> signUp(
            @Valid
            @RequestBody
            SignUpRequest req){
        Long id = authService.signUp(req);
        return ResponseEntity.status(201).body(new SignUpResponse(id));
    }
    @PostMapping("/login")
    public ResponseEntity<Void> login(
            @Valid
            @RequestBody
            SignInRequest req,
            HttpServletRequest request,
            HttpServletResponse response
    ){
        Long userId = authService.signIn(req);

        // 로그인 전에 발급된 세션 ID를 갱신한다.
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }

        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                userId, null, List.of());

        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<MeResponse> me(@AuthenticationPrincipal Long userId){

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(authService.getMe(userId));
    }

}
