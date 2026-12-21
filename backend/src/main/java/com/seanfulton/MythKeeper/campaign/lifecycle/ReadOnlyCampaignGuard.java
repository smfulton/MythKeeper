package com.seanfulton.MythKeeper.campaign.lifecycle;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.common.exception.ConflictException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.RequiredArgsConstructor;

/**
 * A completed or archived campaign is read-only: every change under {@code /api/v1/campaigns/{id}} is refused
 * with 409 here, in one place, so no feature can forget it. Still allowed: opening it again, deleting it,
 * handing it to another member, duplicating it, and leaving it. Non-members pass on and get the usual 404, so its status tells them nothing.
 *
 * <p>A change already under way when the owner archives finishes; only later ones are refused.
 */
@Configuration
@RequiredArgsConstructor
public class ReadOnlyCampaignGuard implements HandlerInterceptor, WebMvcConfigurer {

    private static final Pattern CAMPAIGN_PATH = Pattern.compile("^/api/v1/campaigns/([^/]+)(/.*)?$");

    private static final Pattern MEMBER_PATH = Pattern.compile("^/members/([^/]+)$");

    private static final Set<String> READING = Set.of("GET", "HEAD", "OPTIONS");

    private final CampaignRepository campaigns;

    private final CampaignMemberRepository members;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/v1/campaigns/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String method = request.getMethod();
        if (READING.contains(method)) {
            return true;
        }
        Matcher path = CAMPAIGN_PATH.matcher(request.getRequestURI().substring(request.getContextPath().length()));
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (!path.matches() || auth == null) {
            return true;
        }
        String rest = path.group(2) == null ? "" : path.group(2);
        if (isAllowedAnyway(method, rest, auth.getName())) {
            return true;
        }
        Campaign campaign = campaigns.findByPublicId(path.group(1)).orElse(null);
        if (campaign != null && campaign.getStatus().isReadOnly() && members.existsByCampaignAndUser_Username(campaign, auth.getName())) {
            throw new ConflictException("This campaign is " + campaign.getStatus().name().toLowerCase()
                    + ", so it can't be changed. The owner can open it again.");
        }
        return true;
    }

    static boolean isAllowedAnyway(String method, String rest, String username) {
        if (method.equals("DELETE") && rest.isEmpty()) {
            return true; // delete the campaign
        }
        if (method.equals("PUT") && rest.equals("/status") || method.equals("POST") && rest.equals("/transfer")) {
            return true;
        }
        if (method.equals("POST") && rest.equals("/duplicate")) {
            return true;
        }
        Matcher member = MEMBER_PATH.matcher(rest);
        return method.equals("DELETE") && member.matches() && member.group(1).equals(username); // leave
    }
}
