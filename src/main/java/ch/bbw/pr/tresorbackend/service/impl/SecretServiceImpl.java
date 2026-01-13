package ch.bbw.pr.tresorbackend.service.impl;

import ch.bbw.pr.tresorbackend.model.Secret;
import ch.bbw.pr.tresorbackend.repository.SecretRepository;
import ch.bbw.pr.tresorbackend.service.SafeDbCall; // Falls du das nutzt
import ch.bbw.pr.tresorbackend.service.SecretService;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@AllArgsConstructor
public class SecretServiceImpl implements SecretService {

   private final SecretRepository secretRepository;

   @Override
   public Secret createSecret(Secret secret) {
      // Hier wird einfach gespeichert. Der Controller hat schon alles vorbereitet.
      return secretRepository.save(secret);
   }

   @Override
   public Secret getSecretById(Long secretId) {
      return secretRepository.findById(secretId).orElse(null);
   }

   @Override
   public List<Secret> getAllSecrets() {
      return secretRepository.findAll();
   }

   @Override
   public Secret updateSecret(Secret secret) {
      if (secretRepository.existsById(secret.getId())) {
         return secretRepository.save(secret);
      }
      return null;
   }

   @Override
   public void deleteSecret(Long secretId) {
      secretRepository.deleteById(secretId);
   }

   @Override
   public List<Secret> getSecretsByUserId(Long userId) {
      return secretRepository.findByUserId(userId);
   }
}