package jjs.project.opic.domain.enums;

/** 사용자 권한. 소셜 로그인하면 바로 ROLE_USER가 된다. (추가 정보 입력 단계가 없어서 GUEST는 두지 않는다) */
public enum Role {
    ROLE_USER, ROLE_ADMIN
}
