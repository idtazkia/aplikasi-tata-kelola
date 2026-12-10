package id.ac.tazkia.tatakelola.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class BerandaController {

    @GetMapping("/")
    String beranda() {
        return "beranda";
    }
}
