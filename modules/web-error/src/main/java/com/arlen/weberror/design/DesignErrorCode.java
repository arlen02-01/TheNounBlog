package com.arlen.weberror.design;

import com.arlen.weberror.ErrorCode;
import org.springframework.http.HttpStatus;

public enum DesignErrorCode implements ErrorCode {
    DRAFT_NOT_FOUND(HttpStatus.NOT_FOUND, "디자인 작업본을 찾을 수 없습니다."),
    DOCUMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "디자인 문서를 찾을 수 없습니다."),
    DRAFT_VERSION_CONFLICT(HttpStatus.CONFLICT, "디자인 작업본 버전이 충돌했습니다."),
    DUPLICATE_BLOCK_KEY(HttpStatus.UNPROCESSABLE_CONTENT, "같은 블록 키를 두 번 사용할 수 없습니다."),
    INVALID_BLOCK_PARENT(HttpStatus.UNPROCESSABLE_CONTENT, "부모 블록이 저장 요청에 포함되어 있지 않습니다."),
    BLOCK_PARENT_CYCLE(HttpStatus.UNPROCESSABLE_CONTENT, "블록의 부모 관계에 순환이 있습니다."),
    UNSUPPORTED_SCHEMA_VERSION(HttpStatus.UNPROCESSABLE_CONTENT, "지원하지 않는 디자인 스키마 버전입니다."),
    INVALID_MEDIA_REFERENCE(HttpStatus.UNPROCESSABLE_CONTENT, "이 블로그에서 사용할 수 없는 미디어가 포함되어 있습니다."),
    INVALID_ACTION_DOCUMENT(HttpStatus.UNPROCESSABLE_CONTENT, "동작에 연결된 디자인 문서가 올바르지 않습니다."),
    INVALID_EXTERNAL_URL(HttpStatus.UNPROCESSABLE_CONTENT, "외부 링크에 올바른 HTTP 또는 HTTPS 주소를 입력해 주세요."),
    INVALID_BLOCK_PROPS(HttpStatus.UNPROCESSABLE_CONTENT, "블록의 속성 또는 값이 허용 범위를 벗어났습니다."),
    INVALID_BLOCK_DEFINITION(HttpStatus.UNPROCESSABLE_CONTENT, "블록 정의, 버전 또는 렌더러가 올바르지 않습니다."),
    INACTIVE_BLOCK_DEFINITION(HttpStatus.UNPROCESSABLE_CONTENT, "비활성화된 블록은 새로 추가할 수 없습니다."),
    BLOCK_CHILDREN_NOT_ALLOWED(HttpStatus.UNPROCESSABLE_CONTENT, "이 블록에는 자식 블록을 추가할 수 없습니다."),
    INVALID_PUBLISH_HOME(HttpStatus.UNPROCESSABLE_CONTENT, "디자인을 발행하려면 홈 페이지가 하나 있어야 합니다."),
    PUBLISH_DRAFT_MISSING(HttpStatus.UNPROCESSABLE_CONTENT, "작업본이 없는 문서가 있어 디자인을 발행할 수 없습니다."),
    PUBLIC_PAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "공개 페이지를 찾을 수 없습니다."),
    INVALID_PAGE_SLUG(HttpStatus.UNPROCESSABLE_CONTENT, "페이지 주소는 영문 소문자와 숫자를 하이픈으로 구분할 수 있으며, home은 사용할 수 없습니다."),
    MODAL_SLUG_NOT_ALLOWED(HttpStatus.UNPROCESSABLE_CONTENT, "모달에는 페이지 주소를 지정할 수 없습니다."),
    DUPLICATE_PAGE_SLUG(HttpStatus.CONFLICT, "이 블로그에서 이미 사용 중인 페이지 주소입니다."),
    DOCUMENT_SLUG_CHANGE_NOT_ALLOWED(HttpStatus.UNPROCESSABLE_CONTENT, "홈페이지와 모달의 주소는 변경할 수 없습니다."),
    DESIGN_DOCUMENT_IN_USE(HttpStatus.CONFLICT, "다른 문서의 버튼에 연결되어 있습니다. 연결을 해제한 뒤 삭제해 주세요."),
    HOME_DOCUMENT_DELETE_NOT_ALLOWED(HttpStatus.UNPROCESSABLE_CONTENT, "홈페이지는 삭제할 수 없습니다.");

    private final HttpStatus status;
    private final String detail;

    DesignErrorCode(HttpStatus status, String detail) {
        this.status = status;
        this.detail = detail;
    }

    @Override
    public String code() {
        return name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }

    @Override
    public String detail() {
        return detail;
    }

}

