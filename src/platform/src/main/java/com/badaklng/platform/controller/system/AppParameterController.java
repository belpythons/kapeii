package com.badaklng.platform.controller.system;

import com.badaklng.platform.model.system.AppParameterForm;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppLogService;
import com.badaklng.platform.service.system.AppParameterService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/parameter")
@RequiredArgsConstructor
public class AppParameterController {

    private final AppParameterService parameterService;
    private final AppLogService logService;
    private final PageAccessGuard pageAccessGuard;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppParameterForm.LIST_URL));
        model.addAttribute("parameters", parameterService.findAll());
        return "admin/parameter/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppParameterForm.FORM_URL));
        model.addAttribute("parameter", new AppParameterForm());
        return "admin/parameter/form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable String id, Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppParameterForm.FORM_URL));
        model.addAttribute("parameter", AppParameterForm.from(parameterService.findById(id)));
        return "admin/parameter/form";
    }

    @PostMapping("/save")
    public String save(@ModelAttribute AppParameterForm form, RedirectAttributes ra) {
        pageAccessGuard.requireAction(AppParameterForm.FORM_URL, "SUBMIT");
        parameterService.save(form.toEntity());
        logService.log("SAVE", "AppParameter", "Saved parameter: " + form.getParamId());
        ra.addFlashAttribute("successMsg", "Parameter saved successfully.");
        return "redirect:/admin/parameter";
    }
}
