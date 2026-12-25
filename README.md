# CR Réunions

Application Android (Kotlin + Jetpack Compose) pour enregistrer des réunions, les transcrire,
et produire un compte rendu structuré avec relevé de décisions, exportable en Word (.docx).

## Fonctionnalités

- **Enregistrement audio** en arrière-plan (service de premier plan, format .m4a), avec lecture
  de l'audio depuis le détail d'une réunion.
- **Import** : importez une transcription texte (détection automatique des locuteurs au format
  « Nom : texte ») ou un fichier audio, rangés dans le dossier courant.
- **Transcription d'un audio importé** : depuis le détail d'une réunion avec audio, lancez
  « Transcrire l'audio (lecture + micro) » : le fichier est lu au haut-parleur pendant que la
  reconnaissance vocale embarquée écoute le micro. Les interventions transcrites sont ensuite
  attribuables aux locuteurs, ce qui débloque le compte rendu et la synthèse exécutive.
- **Dossiers et sous-dossiers** : organisez vos réunions dans une arborescence (création,
  renommage, suppression avec déplacement du contenu vers le parent, fil d'Ariane).
- **Tableau de bord** : compteurs cliquables des réunions à exporter, exportées et à venir,
  avec liste filtrée correspondante. Une réunion est marquée « exportée » après chaque export Word.
- **Transcription en direct sur l'appareil** via la reconnaissance vocale embarquée
  (`SpeechRecognizer`, français). Aucun audio ni texte n'est envoyé sur un serveur.
- **Identification des locuteurs par attribution** : on crée les locuteurs (Alice, Bob, …),
  on sélectionne celui qui parle en cours, chaque intervention transcrite lui est attribuée.
  Chaque intervention est modifiable après coup (locuteur, suppression).
- **Relevé de décisions** : on marque une intervention comme « décision » avec responsable
  et échéance. Le compte rendu comporte un tableau des décisions (N°, décision, responsable,
  échéance) puis la transcription complète.
- **Export Word (.docx) généré localement**, avec :
  - un **papier en-tête** configurable : nom de l'organisation, adresse, **logo** et/ou
    **image de trame d'en-tête** (choisis dans les réglages) ;
  - titre, date, durée, participants, tableau des décisions, transcription ;
  - partage via la feuille de partage Android ou enregistrement direct dans le dossier
    Documents (Android 10+).
- **Synthèse exécutive** : génère automatiquement un compte rendu de **2 à 3 pages maximum**
  à partir de la transcription (points clés sélectionnés, relevé de décisions, actions à
  suivre), avec aperçu dans l'application et export Word dédié. La synthèse est calculée
  **localement** par sélection des passages clés (aucun service d'IA cloud) et l'option
  « Synthèse exécutive » est disponible dans la section Export Word.
- **Anonymisation avant export/partage** : les noms des locuteurs et participants sont
  remplacés par des pseudonymes (`Intervenant 1`, `Intervenant 2`, …), y compris dans le
  texte des interventions et les responsables de décisions. L'option est activable à la
  volée à chaque export ou par défaut dans les réglages.

## Confidentialité

- Toutes les données (enregistrements, transcriptions, comptes rendus, images d'en-tête)
  sont stockées dans le stockage privé de l'application.
- L'application **ne déclare aucune permission Internet** : elle ne peut pas envoyer de
  données réseau. La transcription repose uniquement sur la reconnaissance vocale
  embarquée de l'appareil ; si celle-ci n'est pas disponible, l'enregistrement audio
  continue et un message l'indique.
- L'anonymisation est appliquée sur une **copie** du compte rendu au moment de l'export :
  la version originale reste dans l'application.

## Limites connues (v1)

- L'identification des locuteurs est **manuelle** (attribution à la volée), pas une
  diarisation automatique neuronale : une diarisation embarquée complète nécessiterait
  d'intégrer un modèle local (type whisper.cpp + diarisation) plus lourd.
- La transcription en direct dépend du moteur de reconnaissance vocale de l'appareil et
  de la disponibilité du pack de langue français hors ligne.
- La trame d'en-tête est insérée comme image en haut de chaque page, au-dessus du texte
  d'en-tête (pas en filigrane derrière le corps du document).

## Compilation

Prérequis : Android Studio récent (ou JDK 17 + SDK Android 34).

```bash
./gradlew assembleDebug
```

L'APK de debug est généré dans `app/build/outputs/apk/debug/app-debug.apk`.

Ouvrir le projet dans Android Studio permet aussi de lancer l'application sur un
émulateur ou un appareil (permission microphone requise à l'enregistrement).

## Structure

- `data/` : modèles (réunion, intervention, locuteur, réglages) et stockage JSON local.
- `recorder/RecordingService.kt` : enregistrement audio + transcription en direct.
- `cr/` : génération du compte rendu, anonymisation, export DOCX (XML OOXML + ZIP).
- `ui/` : écrans Compose (accueil, enregistrement, détail, réglages).
