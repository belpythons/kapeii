package com.badaklng.platform.controller.system;

import com.badaklng.platform.model.system.AppRoleForm;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppLogService;
import com.badaklng.platform.service.system.AppMenuService;
import com.badaklng.platform.service.system.AppPageService;
import com.badaklng.platform.service.system.AppRoleService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/role")
@RequiredArgsConstructor
public class AppRoleController {

    private final AppRoleService roleService;
    private final AppPageService pageService;
    private final AppMenuService menuService;
    private final AppLogService logService;
    private final PageAccessGuard pageAccessGuard;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppRoleForm.LIST_URL));
        model.addAttribute("roles", roleService.findAll());
        return "admin/role/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppRoleForm.FORM_URL));
        model.addAttribute("role", new AppRoleForm());
        model.addAttribute("allPages", pageService.findAll());
        model.addAttribute("allMenus", menuService.findAll());
        return "admin/role/form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppRoleForm.FORM_URL));
        model.addAttribute("role", AppRoleForm.from(roleService.findById(id)));
        model.addAttribute("allPages", pageService.findAll());
        model.addAttribute("allMenus", menuService.findAll());
        return "admin/role/form";
    }

    @PostMapping("/save")
    public String save(@ModelAttribute("role") AppRoleForm form, RedirectAttributes ra) {
        pageAccessGuard.requireAction(AppRoleForm.FORM_URL, "SUBMIT");
        roleService.save(form.toEntity(), form.getPageActions(), form.getMenuIds());
        logService.log("SAVE", "AppRole", "Saved role: " + form.getRoleName());
        ra.addFlashAttribute("successMsg", "Role saved successfully.");
        return "redirect:/admin/role";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        pageAccessGuard.requireAction(AppRoleForm.LIST_URL, "DELETE");
        roleService.delete(id);
        logService.log("DELETE", "AppRole", "Deactivated role id: " + id);
        ra.addFlashAttribute("successMsg", "Role deactivated.");
        return "redirect:/admin/role";
    }
}
