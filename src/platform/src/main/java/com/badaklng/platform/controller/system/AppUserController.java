package com.badaklng.platform.controller.system;

import com.badaklng.platform.model.system.AppUserForm;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppLogService;
import com.badaklng.platform.service.system.AppRoleService;
import com.badaklng.platform.service.system.AppUserService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/user")
@RequiredArgsConstructor
public class AppUserController {

    private final AppUserService userService;
    private final AppRoleService roleService;
    private final AppLogService logService;
    private final PageAccessGuard pageAccessGuard;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppUserForm.LIST_URL));
        model.addAttribute("users", userService.findAll());
        return "admin/user/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppUserForm.FORM_URL));
        model.addAttribute("user", new AppUserForm());
        model.addAttribute("allRoles", roleService.findAll());
        return "admin/user/form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable String id, Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppUserForm.FORM_URL));
        model.addAttribute("user", AppUserForm.from(userService.findById(id)));
        model.addAttribute("allRoles", roleService.findAll());
        return "admin/user/form";
    }

    @PostMapping("/save")
    public String save(@ModelAttribute("user") AppUserForm form, RedirectAttributes ra) {
        pageAccessGuard.requireAction(AppUserForm.FORM_URL, "SUBMIT");
        userService.save(form.toEntity(), form.getRoleIds());
        logService.log("SAVE", "AppUser", "Saved user: " + form.getUsername());
        ra.addFlashAttribute("successMsg", "User saved successfully.");
        return "redirect:/admin/user";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable String id, RedirectAttributes ra) {
        pageAccessGuard.requireAction(AppUserForm.LIST_URL, "DELETE");
        userService.delete(id);
        logService.log("DELETE", "AppUser", "Deactivated user id: " + id);
        ra.addFlashAttribute("successMsg", "User deactivated.");
        return "redirect:/admin/user";
    }
}
