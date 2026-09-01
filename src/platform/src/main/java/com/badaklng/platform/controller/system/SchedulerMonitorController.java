package com.badaklng.platform.controller.system;

import com.badaklng.platform.dto.SchedulerStatusRow;
import com.badaklng.platform.scheduler.AppSchedulerService;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppLogService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/admin/scheduler")
@RequiredArgsConstructor
public class SchedulerMonitorController {

    public static final String LIST_URL = "/admin/scheduler";

    private final AppSchedulerService schedulerService;
    private final AppLogService logService;
    private final PageAccessGuard pageAccessGuard;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle", pageAccessGuard.require(LIST_URL));
        model.addAttribute("rows", schedulerService.snapshot());
        return "admin/scheduler/list";
    }

    /** JSON poll endpoint used by the page to refresh status without reloading. */
    @GetMapping("/data")
    @ResponseBody
    public List<SchedulerStatusRow> data() {
        pageAccessGuard.require(LIST_URL);
        return schedulerService.snapshot();
    }

    @PostMapping("/{schedule}/start")
    public String start(@PathVariable String schedule, RedirectAttributes ra) {
        pageAccessGuard.require(LIST_URL);
        try {
            String outcome = schedulerService.start(schedule);
            switch (outcome) {
                case AppSchedulerService.OUTCOME_SCHEDULED:
                    flashSuccess(ra, schedule, "scheduled");
                    logService.log("SCHEDULER_START", "Quartz", "Scheduled " + schedule);
                    break;
                case AppSchedulerService.OUTCOME_RESUMED:
                    flashSuccess(ra, schedule, "resumed");
                    logService.log("SCHEDULER_RESUME", "Quartz", "Resumed " + schedule);
                    break;
                case AppSchedulerService.OUTCOME_ALREADY_RUNNING:
                    ra.addFlashAttribute("errorMsg",
                            "Schedule '" + schedule + "' is already running — Start ignored.");
                    break;
                case AppSchedulerService.OUTCOME_BUSY:
                    ra.addFlashAttribute("errorMsg",
                            "Schedule '" + schedule + "' is currently executing — Start ignored.");
                    break;
                default:
                    ra.addFlashAttribute("errorMsg", "Unexpected outcome: " + outcome);
            }
        } catch (Exception ex) {
            ra.addFlashAttribute("errorMsg", "Start failed: " + ex.getMessage());
        }
        return "redirect:/admin/scheduler";
    }

    @PostMapping("/{schedule}/stop")
    public String stop(@PathVariable String schedule, RedirectAttributes ra) {
        pageAccessGuard.require(LIST_URL);
        try {
            String outcome = schedulerService.stop(schedule);
            if (AppSchedulerService.OUTCOME_PAUSED.equals(outcome)) {
                flashSuccess(ra, schedule, "stopped");
                logService.log("SCHEDULER_STOP", "Quartz", "Paused " + schedule);
            } else {
                ra.addFlashAttribute("errorMsg",
                        "Schedule '" + schedule + "' is not registered.");
            }
        } catch (Exception ex) {
            ra.addFlashAttribute("errorMsg", "Stop failed: " + ex.getMessage());
        }
        return "redirect:/admin/scheduler";
    }

    private void flashSuccess(RedirectAttributes ra, String schedule, String verb) {
        ra.addFlashAttribute("successMsg",
                "Schedule '" + schedule + "' " + verb + ".");
    }
}
