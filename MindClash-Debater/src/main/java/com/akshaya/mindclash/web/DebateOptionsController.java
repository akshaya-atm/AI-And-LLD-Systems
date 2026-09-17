package com.akshaya.mindclash.web;

import com.akshaya.mindclash.debate.DebateCatalog;
import com.akshaya.mindclash.debate.DebateOptions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/debate-options")
public class DebateOptionsController {

    private final DebateCatalog debateCatalog;

    public DebateOptionsController(DebateCatalog debateCatalog) {
        this.debateCatalog = debateCatalog;
    }

    @GetMapping
    public DebateOptions getDebateOptions() {
        return debateCatalog.options();
    }
}
