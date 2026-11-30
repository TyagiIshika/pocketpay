package com.ishika.pocketpay.auth;

import com.ishika.pocketpay.user.Role;

/** JWT se nikla hua logged-in user. Controllers me @AuthenticationPrincipal se milta hai. */
public record AuthUser(Long id, String phone, Role role) {
}
