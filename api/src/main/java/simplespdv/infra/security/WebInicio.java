package simplespdv.infra.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import java.nio.file.Path;

// http://localhost:9191/ = o index.html da web (os demais arquivos saem do resource handler do WebConfig)
@Controller
public class WebInicio {
    @Value("${simples.web:./web}")
    private String pastaWeb;

    @GetMapping("/")
    public ResponseEntity<Resource> inicio() {
        Resource index = new FileSystemResource(Path.of(pastaWeb, "index.html"));
        if (!index.exists())
            return ResponseEntity.notFound().build();
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).cacheControl(CacheControl.noCache()).body(index);
    }
}
