package br.com.chamaserv.usuarios;

import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import br.com.chamaserv.usuarios.dto.UsuarioResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Perfil do usuário logado: ver, editar (inclusive a foto) e excluir a conta. */
@Tag(name = "usuarios", description = "Perfil do usuário logado")
@RestController
@RequestMapping("/api/v1/auth/profile/")
public class PerfilController {

    private final UsuarioService usuarios;

    public PerfilController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @GetMapping
    public UsuarioResponse ver(@AuthenticationPrincipal Usuario usuario) {
        return usuarios.resposta(usuario);
    }

    /** Edição parcial em JSON. Só os campos enviados mudam. */
    @RequestMapping(method = {RequestMethod.PATCH, RequestMethod.PUT}, consumes = MediaType.APPLICATION_JSON_VALUE)
    public UsuarioResponse editar(@AuthenticationPrincipal Usuario usuario, @RequestBody Map<String, Object> campos) {
        return usuarios.atualizarPerfil(usuario.getId(), campos, null);
    }

    /** Edição com envio de foto (multipart/form-data, campo "foto_perfil"). */
    @RequestMapping(method = {RequestMethod.PATCH, RequestMethod.PUT},
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UsuarioResponse editarComFoto(@AuthenticationPrincipal Usuario usuario,
            @RequestParam Map<String, String> campos,
            @RequestPart(name = "foto_perfil", required = false) MultipartFile foto) {
        return usuarios.atualizarPerfil(usuario.getId(), UsuarioService.deFormulario(campos), foto);
    }

    /** Exclui a conta (LGPD): apaga os dados pessoais e desativa. Responde 204. */
    @DeleteMapping
    public ResponseEntity<Void> excluir(@AuthenticationPrincipal Usuario usuario) {
        usuarios.anonimizar(usuario.getId());
        return ResponseEntity.noContent().build();
    }
}
