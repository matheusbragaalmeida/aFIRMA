package com.afirma.assina;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class ControleConviteAssineAi {
    @GetMapping({"/assineai/convite", "/assineai/convite/{token}"})
    String pagina(HttpServletResponse resposta, Model modelo) {
        resposta.setHeader("Cache-Control", "no-store");
        resposta.setHeader("Referrer-Policy", "no-referrer");
        modelo.addAttribute("conviteAssineAi", true);
        return "paginas/assinaturas/convite";
    }
}
