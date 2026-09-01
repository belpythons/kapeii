package com.badaklng.platform.controller;

import com.badaklng.platform.model.system.ChangePasswordForm;
import com.badaklng.platform.security.SecurityUtils;
import com.badaklng.platform.service.system.AppLogService;
import com.badaklng.platform.service.system.AppUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpServletRequest;

@Controller
@RequestMapping("/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final AppUserService userService;
    private final AppLogService  logService;

    @GetMapping("/change-password")
    public String changePasswordForm(Model model) {
        model.addAttribute("form", new ChangePasswordForm());
        model.addAttribute("pageTitle", "Change Password");
        return "profile/change-password";
    }

    @PostMapping("/change-password")
    public String changePassword(@ModelAttribute("form") ChangePasswordForm form,
                                 RedirectAttributes ra,
                                 HttpServletRequest request) {
        if (form.getNewPassword() == null || form.getNewPassword().length() < 8) {
            ra.addFlashAttribute("errorMsg", "New password must be at least 8 characters.");
            return "redirect:/profile/change-password";
        }
        if (!form.getNewPassword().equals(form.getConfirmPassword())) {
            ra.addFlashAttribute("errorMsg", "New password and confirmation do not match.");
            return "redirect:/profile/change-password";
        }
        String username = SecurityUtils.getCurrentUsername();
        try {
            userService.changePassword(username, form.getCurrentPassword(), form.getNewPassword());
            logService.log("CHANGE_PASSWORD", "Profile", "Password changed for: " + username, null, null, request);
            ra.addFlashAttribute("successMsg", "Password changed successfully.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/profile/change-password";
    }
}
