package com.badaklng.platform.controller.system;

import com.badaklng.platform.model.system.AppPageForm;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppLogService;
import com.badaklng.platform.service.system.AppPageService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/page")
@RequiredArgsConstructor
public class AppPageController {

    private final AppPageService pageService;
    private final AppLogService logService;
    private final PageAccessGuard pageAccessGuard;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppPageForm.LIST_URL));
        model.addAttribute("pages", pageService.findAll());
        return "admin/page/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppPageForm.FORM_URL));
        model.addAttribute("page", new AppPageForm());
        return "admin/page/form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppPageForm.FORM_URL));
        model.addAttribute("page", AppPageForm.from(pageService.findById(id)));
        return "admin/page/form";
    }

    @PostMapping("/save")
    public String save(@ModelAttribute("page") AppPageForm form, RedirectAttributes ra) {
        pageAccessGuard.requireAction(AppPageForm.FORM_URL, "SUBMIT");
        pageService.save(form.toEntity());
        logService.log("SAVE", "AppPage", "Saved page: " + form.getPageUrl());
        ra.addFlashAttribute("successMsg", "Page saved successfully.");
        return "redirect:/admin/page";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        pageAccessGuard.requireAction(AppPageForm.LIST_URL, "DELETE");
        pageService.delete(id);
        logService.log("DELETE", "AppPage", "Deactivated page id: " + id);
        ra.addFlashAttribute("successMsg", "Page deactivated.");
        return "redirect:/admin/page";
    }
}
