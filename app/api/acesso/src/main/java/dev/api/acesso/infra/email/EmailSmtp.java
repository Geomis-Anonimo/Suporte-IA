package dev.api.acesso.infra.email;

import dev.api.acesso.core.application.port.EmailPort;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Envio por SMTP (ex.: Gmail com senha de app, porta 587 com STARTTLS obrigatorio). O envio em si roda numa
 * thread separada: a resposta da api leva o mesmo tempo exista ou nao o e-mail (nao da para descobrir contas
 * pelo tempo). Falhas vao para o log sem o destinatario nem o texto.
 */
public class EmailSmtp implements EmailPort {
    private static final Logger LOG = LoggerFactory.getLogger(EmailSmtp.class);

    private final JavaMailSender smtp;
    private final String remetente;
    private final ExecutorService fila = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "envio-email");
        t.setDaemon(true);
        return t;
    });

    /** @param smtp nulo quando SMTP_HOST nao esta configurado */
    public EmailSmtp(JavaMailSender smtp, String remetente) {
        this.smtp = smtp;
        this.remetente = remetente;
    }

    @Override
    public void enviar(String para, String assunto, String texto) {
        if (smtp == null || remetente == null || remetente.isBlank())
            throw new EmailIndisponivelException("Envio de e-mail nao configurado", null);
        SimpleMailMessage mensagem = new SimpleMailMessage();
        mensagem.setFrom(remetente);
        mensagem.setTo(para);
        mensagem.setSubject(assunto);
        mensagem.setText(texto);
        fila.submit(() -> {
            try {
                smtp.send(mensagem);
            } catch (RuntimeException e) {
                LOG.error("Falha ao enviar e-mail ({}): {}", assunto, e.getClass().getSimpleName());
            }
        });
    }
}
