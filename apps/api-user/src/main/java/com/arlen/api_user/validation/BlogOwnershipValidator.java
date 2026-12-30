package com.arlen.api_user.validation;

import com.arlen.persistence.entity.Blog;
import com.arlen.persistence.enums.UserStatus;
import com.arlen.persistence.repository.BlogRepository;
import com.arlen.persistence.repository.UserRepository;
import com.arlen.weberror.ApiException;
import com.arlen.weberror.auth.AuthErrorCode;
import com.arlen.weberror.blog.BlogErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
@RequiredArgsConstructor
public class BlogOwnershipValidator {
    private final UserRepository userRepository;
    private final BlogRepository blogRepository;

    /**
     * 1. 유저 ID 유효검증 (No DeletedAt, Is ACTIVE)<br>
     * 2. 블로그 ID 유효검증 (No DeletedAt)<br>
     * 3. 블로그의 소유주 일치 검증 (blog.OwnerUserId == userId)
     *
     * @return Blog
     */
    public Blog requireOwnedBlog(Long userId, Long blogId){
        //1. 유저 ID 유효검증 (No DeletedAt, Is ACTIVE)
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account -> UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));

        //2. 블로그 ID 유효검증 (No DeletedAt)
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()->new ApiException(BlogErrorCode.BLOG_NOT_FOUND));

        //블로그의 소유주 일치 검증 (blog.OwnerUserId == userId)
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        return blog;
    }

    /**
     * 1. 유저 ID 유효검증 (No DeletedAt, Is ACTIVE)<br>
     * 2. 블로그 ID 유효검증 (No DeletedAt)<br>
     * 3. 블로그의 소유주 일치 검증 (blog.OwnerUserId == userId)<br>
     * **블로그에 비관적 쓰기 락을 겁니다.**
     *
     * @return Blog
     */
    public Blog requireOwnedBlogForUpdate(Long userId, Long blogId){
        //1. 유저 ID 유효검증 (No DeletedAt, Is ACTIVE)
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account -> UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));

        //2. 블로그 ID 유효검증 (No DeletedAt)
        Blog blog = blogRepository.findForUpdateByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()->new ApiException(BlogErrorCode.BLOG_NOT_FOUND));

        //블로그의 소유주 일치 검증 (blog.OwnerUserId == userId)
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        return blog;
    }
}
