package com.arlen.api_user.auth;

import com.arlen.api_user.auth.dto.request.SignInRequest;
import com.arlen.api_user.auth.dto.request.SignUpRequest;
import com.arlen.api_user.auth.dto.response.MeResponse;
import com.arlen.persistence.entity.User;
import com.arlen.persistence.repository.UserRepository;
import com.arlen.weberror.ApiException;
import com.arlen.weberror.auth.AuthErrorCode;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    public Long signUp(SignUpRequest req){
        if(userRepository.existsByEmail(req.email())){
            throw new ApiException(AuthErrorCode.DUPLICATE_EMAIL);
        }
        User user = new User();
        user.setEmail(req.email());
        user.setNickname(req.nickname());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        long id;
        try{
            id = userRepository.save(user).getUserId();
        }catch (DataIntegrityViolationException e){//동시 가입 등으로 DB의 이메일 고유 제약에 걸리면 DUPLICATE_EMAIL을 반환한다.
            if(isEmailUniqueViolation(e)){
                throw new ApiException(AuthErrorCode.DUPLICATE_EMAIL);
            }
            throw e;
        }
        return id;
    }
    private boolean isEmailUniqueViolation(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && "users_email_key".equals(violation.getConstraintName())) {
                return true;
            }
        }
        return false;
    }

    public Long signIn(SignInRequest req){
        User user = userRepository.findByEmailAndDeletedAtIsNull(req.email())
                .orElseThrow(()-> new ApiException(AuthErrorCode.INVALID_CREDENTIALS));
        if(!"ACTIVE".equals(user.getStatus())
            || !passwordEncoder.matches(req.password(), user.getPasswordHash())){
            throw new ApiException(AuthErrorCode.INVALID_CREDENTIALS);
        }
        return user.getUserId();
    }

    public MeResponse getMe(Long userId){
        if(userId == null){
            throw new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED);
        }
        User user = userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account -> "ACTIVE".equals(account.getStatus()))
                .orElseThrow(() -> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));

        return new MeResponse(user.getUserId(), user.getNickname(), user.getEmail());
    }
}
