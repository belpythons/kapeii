package com.badaklng.platform.controller.system;

import com.badaklng.platform.dto.DataTableResponse;
import com.badaklng.platform.entity.system.AppMail;
import com.badaklng.platform.model.system.AppMailForm;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppLogService;
import com.badaklng.platform.service.system.AppMailService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.text.SimpleDateFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin/mail")
@RequiredArgsConstructor
public class AppMailController {

    private final AppMailService mailService;
    private final AppLogService logService;
    private final PageAccessGuard pageAccessGuard;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(AppMailForm.LIST_URL));
        return "admin/mail/list";
    }

    @PostMapping("/data")
    @ResponseBody
    public DataTableResponse<Map<String, Object>> data(@ModelAttribute AppMailForm form) {
        try {
            int pageSize = Math.max(form.getLength(), 1);
            int pageNum  = form.getStart() / pageSize;

            PageRequest pageable = PageRequest.of(pageNum, pageSize, Sort.by("createdDate").descending());
            Page<AppMail> page = mailService.findFiltered(form, pageable);

            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
            List<Map<String, Object>> rows = page.getContent().stream().map(m -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("mailId",      m.getMailId());
                row.put("mailTo",      m.getMailTo());
                row.put("mailCc",      m.getMailCc());
                row.put("mailBcc",     m.getMailBcc());
                row.put("mailSubject", m.getMailSubject());
                row.put("mailBody",    m.getMailBody());
                row.put("mailKey",     m.getMailKey());
                row.put("mailRetry",   m.getMailRetry());
                row.put("mailError",   m.getMailError());
                row.put("createdDate", m.getCreatedDate() != null ? sdf.format(m.getCreatedDate()) : "");
                row.put("mailSent",    m.getMailSent()    != null ? sdf.format(m.getMailSent())    : "");
                row.put("status",      deriveStatus(m));
                return row;
            }).collect(Collectors.toList());

            return new DataTableResponse<>(
                    form.getDraw(),
                    mailService.countTotal(),
                    page.getTotalElements(),
                    rows);

        } catch (Exception e) {
            return DataTableResponse.error(form.getDraw(), e.getMessage());
        }
    }

    @PostMapping("/{id}/retry")
    public String retry(@PathVariable String id, RedirectAttributes ra) {
        pageAccessGuard.require(AppMailForm.LIST_URL);
        try {
            mailService.retry(id);
            logService.log("MAIL_RETRY", "AppMail", "Reset retry counter for mail " + id);
            ra.addFlashAttribute("successMsg", "Mail queued for retry.");
        } catch (IllegalStateException ex) {
            ra.addFlashAttribute("errorMsg", ex.getMessage());
        }
        return "redirect:/admin/mail";
    }

    private static String deriveStatus(AppMail m) {
        if (m.getMailSent() != null) return "SENT";
        if (m.getMailRetry() != null && m.getMailRetry() > 0) return "FAILED";
        return "PENDING";
    }
}
