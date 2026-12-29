/* BitChord + website language selector.
   English is the default content in index.html; this file only swaps text.
   Anglicisms that sound natural (Liquid Glass, Material You, widgets,
   Canvas, Smart Search, karaoke, stems, Stories...) stay in English. */
(function () {
  var LANGS = [
    { code: 'en', name: 'English', label: 'EN' },
    { code: 'es', name: 'Español', label: 'ES' },
    { code: 'fr', name: 'Français', label: 'FR' },
    { code: 'it', name: 'Italiano', label: 'IT' },
    { code: 'pt', name: 'Português', label: 'PT' },
    { code: 'hi', name: 'हिन्दी', label: 'हि' },
    { code: 'fil', name: 'Filipino', label: 'FIL' }
  ];

  var T = {
    en: {
      title: 'BitChord + — karaoke with real stems, on any phone',
      meta: 'BitChord + is an unofficial, open-source fork of BitChord for Android: real-stem karaoke on any phone, Smart Search, Liquid Glass or Material You, widgets and a customizable lock screen.',
      h1: 'Karaoke that actually works on your phone',
      tag: 'BitChord + is an unofficial, open-source fork of <a href="https://github.com/TeamBitChord/BitChord">BitChord</a> for Android — real-stem karaoke on any phone, Smart Search, Liquid Glass or Material You, widgets and a customizable lock screen. Community-driven: your ideas shape the app.',
      download: 'Download',
      obtainium: 'Add to Obtainium',
      support: 'Support BitChord +',
      cap1: 'Karaoke, real stems', cap2: 'Player with Canvas', cap3: 'Album page',
      cap4: 'Lock screen · Material You', cap5: 'Lock screen · Liquid Glass',
      cap6: 'Lock screen · Canvas', cap7: 'Widgets (beta)', cap8: 'Home',
      cap9: 'Explore', cap10: 'Share to Stories',
      addsH: 'What BitChord + adds',
      add1: '<strong>Real-stem karaoke on any phone</strong> — instruments always available, clean vocal isolation, cached stems.',
      add2: '<strong>Smart Search</strong> — the right artist, album or song first, with optional Gemini AI using your own key.',
      add3: '<strong>Liquid Glass or Material You</strong> — one style switch across the whole app, with equal sliders for both.',
      add4: '<strong>Explore, two ways</strong> — monochromatic duotone cards or vivid Spotify-style cards.',
      add5: '<strong>Widgets (beta) and a customizable lock screen</strong> — Canvas or Apple Music animated artwork, tinted by the song.',
      add6: '<strong>Optional Google Drive backup</strong> — your data in a hidden folder in your own Drive. See the <a href="privacy.html">privacy policy</a>.',
      add7: '<strong>And lots of little things</strong> — official-video badges, Apple Music-style popular-track dots, Spotify-style album info, Stories sharing with moving Canvas, and importing your downloads from the original BitChord.',
      dataH: 'Your data stays yours',
      dataP: 'BitChord + has no servers of its own and no accounts. Your library, settings and listening history live on your phone. The optional Google Drive backup goes only to your own Drive, in a hidden folder only this app can see. Read the full <a href="privacy.html">privacy policy</a>.',
      ossH: 'Open source',
      ossP: 'BitChord + is free software under the <a href="https://www.gnu.org/licenses/gpl-3.0.html">GNU GPLv3</a>. It is a community fork of BitChord by TeamBitChord and is not affiliated with or endorsed by them. All credit for the original app goes to them.',
      fPrivacy: 'Privacy policy', fSource: 'Source code', fCommunity: 'Community'
    },
    es: {
      title: 'BitChord + — karaoke con stems reales, en cualquier móvil',
      meta: 'BitChord + es un fork no oficial y open source de BitChord para Android: karaoke con stems reales en cualquier móvil, Smart Search, Liquid Glass o Material You, widgets y pantalla de bloqueo personalizable.',
      h1: 'Karaoke que funciona de verdad en tu móvil',
      tag: 'BitChord + es un fork no oficial y open source de <a href="https://github.com/TeamBitChord/BitChord">BitChord</a> para Android: karaoke con stems reales en cualquier móvil, Smart Search, Liquid Glass o Material You, widgets y pantalla de bloqueo personalizable. Hecho con la comunidad: tus ideas dan forma a la app.',
      download: 'Descargar',
      obtainium: 'Añadir a Obtainium',
      support: 'Apoyar BitChord +',
      cap1: 'Karaoke, stems reales', cap2: 'Reproductor con Canvas', cap3: 'Página del álbum',
      cap4: 'Bloqueo · Material You', cap5: 'Bloqueo · Liquid Glass',
      cap6: 'Bloqueo · Canvas', cap7: 'Widgets (beta)', cap8: 'Inicio',
      cap9: 'Explorar', cap10: 'Compartir en Stories',
      addsH: 'Lo que añade BitChord +',
      add1: '<strong>Karaoke con stems reales en cualquier móvil</strong>: instrumentos siempre disponibles, voz aislada limpia y stems en caché.',
      add2: '<strong>Smart Search</strong>: el artista, álbum o canción correctos primero, con Gemini AI opcional usando tu propia clave.',
      add3: '<strong>Liquid Glass o Material You</strong>: un solo interruptor de estilo para toda la app, con los mismos sliders en ambos.',
      add4: '<strong>Explorar, de dos maneras</strong>: tarjetas duotono monocromáticas o tarjetas vivas estilo Spotify.',
      add5: '<strong>Widgets (beta) y pantalla de bloqueo personalizable</strong>: Canvas o portada animada de Apple Music, teñidos por la canción.',
      add6: '<strong>Copia opcional en Google Drive</strong>: tus datos en una carpeta oculta de tu propio Drive. Mira la <a href="privacy.html">política de privacidad</a>.',
      add7: '<strong>Y un montón de cositas</strong>: insignias de vídeo oficial, puntitos de populares estilo Apple Music, información del álbum estilo Spotify, compartir en Stories con Canvas en movimiento e importar tus descargas del BitChord original.',
      dataH: 'Tus datos siguen siendo tuyos',
      dataP: 'BitChord + no tiene servidores propios ni cuentas. Tu biblioteca, ajustes e historial viven en tu móvil. La copia opcional de Google Drive va solo a tu propio Drive, en una carpeta oculta que solo esta app puede ver. Lee la <a href="privacy.html">política de privacidad</a> completa.',
      ossH: 'Código abierto',
      ossP: 'BitChord + es software libre bajo la <a href="https://www.gnu.org/licenses/gpl-3.0.html">GNU GPLv3</a>. Es un fork de la comunidad de BitChord, de TeamBitChord, y no está afiliado ni respaldado por ellos. Todo el mérito de la app original es suyo.',
      fPrivacy: 'Política de privacidad', fSource: 'Código fuente', fCommunity: 'Comunidad'
    },
    fr: {
      title: 'BitChord + — karaoké avec de vrais stems, sur n’importe quel téléphone',
      meta: 'BitChord + est un fork non officiel et open source de BitChord pour Android : karaoké avec de vrais stems sur n’importe quel téléphone, Smart Search, Liquid Glass ou Material You, widgets et écran de verrouillage personnalisable.',
      h1: 'Un karaoké qui marche vraiment sur ton téléphone',
      tag: 'BitChord + est un fork non officiel et open source de <a href="https://github.com/TeamBitChord/BitChord">BitChord</a> pour Android : karaoké avec de vrais stems sur n’importe quel téléphone, Smart Search, Liquid Glass ou Material You, widgets et écran de verrouillage personnalisable. Porté par la communauté : tes idées façonnent l’app.',
      download: 'Télécharger',
      obtainium: 'Ajouter à Obtainium',
      support: 'Soutenir BitChord +',
      cap1: 'Karaoké, vrais stems', cap2: 'Lecteur avec Canvas', cap3: 'Page de l’album',
      cap4: 'Verrouillage · Material You', cap5: 'Verrouillage · Liquid Glass',
      cap6: 'Verrouillage · Canvas', cap7: 'Widgets (bêta)', cap8: 'Accueil',
      cap9: 'Explorer', cap10: 'Partager en Stories',
      addsH: 'Ce que BitChord + ajoute',
      add1: '<strong>Karaoké avec de vrais stems sur n’importe quel téléphone</strong> : instruments toujours disponibles, voix isolée proprement, stems en cache.',
      add2: '<strong>Smart Search</strong> : le bon artiste, album ou morceau en premier, avec Gemini AI en option, avec ta propre clé.',
      add3: '<strong>Liquid Glass ou Material You</strong> : un seul interrupteur de style pour toute l’app, avec les mêmes sliders des deux côtés.',
      add4: '<strong>Explorer, de deux façons</strong> : cartes duotone monochromes ou cartes vives façon Spotify.',
      add5: '<strong>Widgets (bêta) et écran de verrouillage personnalisable</strong> : Canvas ou pochette animée Apple Music, teintés par le morceau.',
      add6: '<strong>Sauvegarde Google Drive en option</strong> : tes données dans un dossier caché de ton propre Drive. Voir la <a href="privacy.html">politique de confidentialité</a>.',
      add7: '<strong>Et plein de petites choses</strong> : badges de vidéo officielle, points de titres populaires façon Apple Music, infos d’album façon Spotify, partage en Stories avec Canvas animé, et import de tes téléchargements du BitChord original.',
      dataH: 'Tes données restent à toi',
      dataP: 'BitChord + n’a ni serveurs propres ni comptes. Ta bibliothèque, tes réglages et ton historique vivent sur ton téléphone. La sauvegarde Google Drive en option va uniquement dans ton propre Drive, dans un dossier caché que seule cette app peut voir. Lis la <a href="privacy.html">politique de confidentialité</a> complète.',
      ossH: 'Open source',
      ossP: 'BitChord + est un logiciel libre sous <a href="https://www.gnu.org/licenses/gpl-3.0.html">GNU GPLv3</a>. C’est un fork communautaire de BitChord, par TeamBitChord, sans affiliation ni soutien de leur part. Tout le mérite de l’app originale leur revient.',
      fPrivacy: 'Politique de confidentialité', fSource: 'Code source', fCommunity: 'Communauté'
    },
    it: {
      title: 'BitChord + — karaoke con stems reali, su qualsiasi telefono',
      meta: 'BitChord + è un fork non ufficiale e open source di BitChord per Android: karaoke con stems reali su qualsiasi telefono, Smart Search, Liquid Glass o Material You, widget e schermata di blocco personalizzabile.',
      h1: 'Karaoke che funziona davvero sul tuo telefono',
      tag: 'BitChord + è un fork non ufficiale e open source di <a href="https://github.com/TeamBitChord/BitChord">BitChord</a> per Android: karaoke con stems reali su qualsiasi telefono, Smart Search, Liquid Glass o Material You, widget e schermata di blocco personalizzabile. Guidato dalla community: le tue idee danno forma all’app.',
      download: 'Scarica',
      obtainium: 'Aggiungi a Obtainium',
      support: 'Sostieni BitChord +',
      cap1: 'Karaoke, stems reali', cap2: 'Player con Canvas', cap3: 'Pagina dell’album',
      cap4: 'Blocco · Material You', cap5: 'Blocco · Liquid Glass',
      cap6: 'Blocco · Canvas', cap7: 'Widget (beta)', cap8: 'Home',
      cap9: 'Esplora', cap10: 'Condividi nelle Stories',
      addsH: 'Cosa aggiunge BitChord +',
      add1: '<strong>Karaoke con stems reali su qualsiasi telefono</strong>: strumenti sempre disponibili, voce isolata pulita, stems in cache.',
      add2: '<strong>Smart Search</strong>: l’artista, l’album o il brano giusto per primo, con Gemini AI opzionale usando la tua chiave.',
      add3: '<strong>Liquid Glass o Material You</strong>: un solo interruttore di stile per tutta l’app, con gli stessi slider per entrambi.',
      add4: '<strong>Esplora, in due modi</strong>: card duotone monocromatiche o card vivaci in stile Spotify.',
      add5: '<strong>Widget (beta) e schermata di blocco personalizzabile</strong>: Canvas o copertina animata Apple Music, colorati dal brano.',
      add6: '<strong>Backup opzionale su Google Drive</strong>: i tuoi dati in una cartella nascosta del tuo Drive. Vedi l’<a href="privacy.html">informativa sulla privacy</a>.',
      add7: '<strong>E tante piccole cose</strong>: badge dei video ufficiali, puntini dei brani popolari in stile Apple Music, info album in stile Spotify, condivisione nelle Stories con Canvas in movimento e importazione dei download dal BitChord originale.',
      dataH: 'I tuoi dati restano tuoi',
      dataP: 'BitChord + non ha server propri né account. Libreria, impostazioni e cronologia vivono sul tuo telefono. Il backup opzionale su Google Drive va solo nel tuo Drive, in una cartella nascosta che solo questa app può vedere. Leggi l’<a href="privacy.html">informativa sulla privacy</a> completa.',
      ossH: 'Open source',
      ossP: 'BitChord + è software libero sotto <a href="https://www.gnu.org/licenses/gpl-3.0.html">GNU GPLv3</a>. È un fork della community di BitChord, di TeamBitChord, e non è affiliato né approvato da loro. Tutto il merito dell’app originale va a loro.',
      fPrivacy: 'Informativa sulla privacy', fSource: 'Codice sorgente', fCommunity: 'Community'
    },
    pt: {
      title: 'BitChord + — karaoke com stems reais, em qualquer telemóvel',
      meta: 'O BitChord + é um fork não oficial e open source do BitChord para Android: karaoke com stems reais em qualquer telemóvel, Smart Search, Liquid Glass ou Material You, widgets e ecrã de bloqueio personalizável.',
      h1: 'Karaoke que funciona mesmo no teu telemóvel',
      tag: 'O BitChord + é um fork não oficial e open source do <a href="https://github.com/TeamBitChord/BitChord">BitChord</a> para Android: karaoke com stems reais em qualquer telemóvel, Smart Search, Liquid Glass ou Material You, widgets e ecrã de bloqueio personalizável. Feito com a comunidade: as tuas ideias dão forma à app.',
      download: 'Descarregar',
      obtainium: 'Adicionar ao Obtainium',
      support: 'Apoiar o BitChord +',
      cap1: 'Karaoke, stems reais', cap2: 'Leitor com Canvas', cap3: 'Página do álbum',
      cap4: 'Bloqueio · Material You', cap5: 'Bloqueio · Liquid Glass',
      cap6: 'Bloqueio · Canvas', cap7: 'Widgets (beta)', cap8: 'Início',
      cap9: 'Explorar', cap10: 'Partilhar nas Stories',
      addsH: 'O que o BitChord + acrescenta',
      add1: '<strong>Karaoke com stems reais em qualquer telemóvel</strong>: instrumentos sempre disponíveis, voz isolada limpa, stems em cache.',
      add2: '<strong>Smart Search</strong>: o artista, álbum ou música certos primeiro, com Gemini AI opcional usando a tua própria chave.',
      add3: '<strong>Liquid Glass ou Material You</strong>: um só interruptor de estilo para toda a app, com os mesmos sliders nos dois.',
      add4: '<strong>Explorar, de duas maneiras</strong>: cartões duotone monocromáticos ou cartões vivos ao estilo Spotify.',
      add5: '<strong>Widgets (beta) e ecrã de bloqueio personalizável</strong>: Canvas ou capa animada da Apple Music, tingidos pela música.',
      add6: '<strong>Cópia opcional no Google Drive</strong>: os teus dados numa pasta oculta do teu próprio Drive. Vê a <a href="privacy.html">política de privacidade</a>.',
      add7: '<strong>E montes de coisinhas</strong>: insígnias de vídeo oficial, pontinhos de populares ao estilo Apple Music, informação do álbum ao estilo Spotify, partilha nas Stories com Canvas em movimento e importar os teus downloads do BitChord original.',
      dataH: 'Os teus dados continuam teus',
      dataP: 'O BitChord + não tem servidores próprios nem contas. A tua biblioteca, definições e histórico vivem no teu telemóvel. A cópia opcional do Google Drive vai só para o teu próprio Drive, numa pasta oculta que só esta app consegue ver. Lê a <a href="privacy.html">política de privacidade</a> completa.',
      ossH: 'Código aberto',
      ossP: 'O BitChord + é software livre sob a <a href="https://www.gnu.org/licenses/gpl-3.0.html">GNU GPLv3</a>. É um fork da comunidade do BitChord, da TeamBitChord, e não é afiliado nem apoiado por eles. Todo o mérito da app original é deles.',
      fPrivacy: 'Política de privacidade', fSource: 'Código-fonte', fCommunity: 'Comunidade'
    },
    hi: {
      title: 'BitChord + — किसी भी फ़ोन पर असली stems के साथ karaoke',
      meta: 'BitChord + Android के लिए BitChord का एक अनाधिकारिक, open source fork है: किसी भी फ़ोन पर असली stems वाला karaoke, Smart Search, Liquid Glass या Material You, widgets और customizable lock screen।',
      h1: 'Karaoke जो सच में आपके फ़ोन पर चलता है',
      tag: 'BitChord + Android के लिए <a href="https://github.com/TeamBitChord/BitChord">BitChord</a> का एक अनाधिकारिक, open source fork है — किसी भी फ़ोन पर असली stems वाला karaoke, Smart Search, Liquid Glass या Material You, widgets और customizable lock screen। Community के साथ बना है: आपके ideas ही app को आकार देते हैं।',
      download: 'डाउनलोड करें',
      obtainium: 'Obtainium में जोड़ें',
      support: 'BitChord + को support करें',
      cap1: 'Karaoke, असली stems', cap2: 'Canvas के साथ player', cap3: 'Album page',
      cap4: 'Lock screen · Material You', cap5: 'Lock screen · Liquid Glass',
      cap6: 'Lock screen · Canvas', cap7: 'Widgets (beta)', cap8: 'Home',
      cap9: 'Explore', cap10: 'Stories पर share करें',
      addsH: 'BitChord + क्या जोड़ता है',
      add1: '<strong>किसी भी फ़ोन पर असली stems वाला karaoke</strong> — instruments हमेशा उपलब्ध, साफ़ vocal isolation, cached stems।',
      add2: '<strong>Smart Search</strong> — सही artist, album या गाना सबसे पहले, अपनी key के साथ optional Gemini AI।',
      add3: '<strong>Liquid Glass या Material You</strong> — पूरी app के लिए एक ही style switch, दोनों के लिए बराबर sliders।',
      add4: '<strong>Explore, दो तरीकों से</strong> — monochromatic duotone cards या चमकीले Spotify-style cards।',
      add5: '<strong>Widgets (beta) और customizable lock screen</strong> — Canvas या Apple Music animated artwork, गाने के रंग में रंगा हुआ।',
      add6: '<strong>Optional Google Drive backup</strong> — आपका data आपके अपने Drive के hidden folder में। <a href="privacy.html">privacy policy</a> देखें।',
      add7: '<strong>और ढेर सारी छोटी-छोटी चीज़ें</strong> — official-video badges, Apple Music-style popular-track dots, Spotify-style album info, चलते Canvas के साथ Stories sharing, और original BitChord से आपके downloads import करना।',
      dataH: 'आपका data आपका ही रहता है',
      dataP: 'BitChord + के अपने कोई servers नहीं हैं और न ही accounts। आपकी library, settings और listening history आपके फ़ोन पर रहती है। Optional Google Drive backup सिर्फ़ आपके अपने Drive में जाता है, एक hidden folder में जिसे सिर्फ़ यही app देख सकती है। पूरी <a href="privacy.html">privacy policy</a> पढ़ें।',
      ossH: 'Open source',
      ossP: 'BitChord + <a href="https://www.gnu.org/licenses/gpl-3.0.html">GNU GPLv3</a> के तहत free software है। यह TeamBitChord के BitChord का community fork है और उनसे affiliated या endorsed नहीं है। Original app का सारा credit उन्हें जाता है।',
      fPrivacy: 'Privacy policy', fSource: 'Source code', fCommunity: 'Community'
    },
    fil: {
      title: 'BitChord + — karaoke na may tunay na stems, sa kahit anong phone',
      meta: 'Ang BitChord + ay isang unofficial, open-source na fork ng BitChord para sa Android: karaoke na may tunay na stems sa kahit anong phone, Smart Search, Liquid Glass o Material You, widgets at customizable na lock screen.',
      h1: 'Karaoke na talagang gumagana sa phone mo',
      tag: 'Ang BitChord + ay isang unofficial, open-source na fork ng <a href="https://github.com/TeamBitChord/BitChord">BitChord</a> para sa Android — karaoke na may tunay na stems sa kahit anong phone, Smart Search, Liquid Glass o Material You, widgets at customizable na lock screen. Gawa kasama ang community: ang ideas mo ang humuhubog sa app.',
      download: 'I-download',
      obtainium: 'Idagdag sa Obtainium',
      support: 'Suportahan ang BitChord +',
      cap1: 'Karaoke, tunay na stems', cap2: 'Player na may Canvas', cap3: 'Album page',
      cap4: 'Lock screen · Material You', cap5: 'Lock screen · Liquid Glass',
      cap6: 'Lock screen · Canvas', cap7: 'Widgets (beta)', cap8: 'Home',
      cap9: 'Explore', cap10: 'I-share sa Stories',
      addsH: 'Ano ang idinadagdag ng BitChord +',
      add1: '<strong>Karaoke na may tunay na stems sa kahit anong phone</strong> — laging available ang instruments, malinis na vocal isolation, naka-cache na stems.',
      add2: '<strong>Smart Search</strong> — ang tamang artist, album o kanta ang nauuna, may optional na Gemini AI gamit ang sarili mong key.',
      add3: '<strong>Liquid Glass o Material You</strong> — isang style switch para sa buong app, pantay ang sliders ng dalawa.',
      add4: '<strong>Explore, sa dalawang paraan</strong> — monochromatic duotone cards o makukulay na Spotify-style cards.',
      add5: '<strong>Widgets (beta) at customizable na lock screen</strong> — Canvas o Apple Music animated artwork, kinulayan ng kanta.',
      add6: '<strong>Optional na Google Drive backup</strong> — ang data mo sa hidden folder ng sarili mong Drive. Tingnan ang <a href="privacy.html">privacy policy</a>.',
      add7: '<strong>At maraming maliliit na bagay</strong> — official-video badges, Apple Music-style popular-track dots, Spotify-style album info, Stories sharing na may gumagalaw na Canvas, at pag-import ng downloads mo mula sa original na BitChord.',
      dataH: 'Sa iyo pa rin ang data mo',
      dataP: 'Walang sariling servers o accounts ang BitChord +. Ang library, settings at listening history mo ay nasa phone mo lang. Ang optional na Google Drive backup ay sa sarili mong Drive lang napupunta, sa hidden folder na ang app lang na ito ang nakakakita. Basahin ang buong <a href="privacy.html">privacy policy</a>.',
      ossH: 'Open source',
      ossP: 'Free software ang BitChord + sa ilalim ng <a href="https://www.gnu.org/licenses/gpl-3.0.html">GNU GPLv3</a>. Community fork ito ng BitChord ng TeamBitChord at hindi affiliated o endorsed nila. Lahat ng credit para sa original na app ay sa kanila.',
      fPrivacy: 'Privacy policy', fSource: 'Source code', fCommunity: 'Community'
    }
  };

  function supported(code) {
    if (!code) return null;
    code = code.toLowerCase();
    if (code.indexOf('fil') === 0 || code.indexOf('tl') === 0) return 'fil';
    var base = code.split('-')[0];
    return T[base] ? base : null;
  }

  function initialLang() {
    try {
      var saved = localStorage.getItem('bitchord-lang');
      if (saved && T[saved]) return saved;
    } catch (e) {}
    var nav = navigator.languages || [navigator.language];
    for (var i = 0; i < nav.length; i++) {
      var hit = supported(nav[i]);
      if (hit) return hit;
    }
    return 'en';
  }

  var current = 'en';
  var btn, menu;

  function apply(lang) {
    if (!T[lang]) lang = 'en';
    current = lang;
    var dict = T[lang];
    document.documentElement.lang = lang;
    document.title = dict.title;
    var meta = document.querySelector('meta[name="description"]');
    if (meta) meta.setAttribute('content', dict.meta);
    document.querySelectorAll('[data-i18n]').forEach(function (el) {
      var key = el.getAttribute('data-i18n');
      if (dict[key] == null) return;
      if (el.hasAttribute('data-i18n-text')) {
        // Keep leading icon/svg, swap only the trailing text node.
        var node = null;
        for (var i = el.childNodes.length - 1; i >= 0; i--) {
          if (el.childNodes[i].nodeType === 3 && el.childNodes[i].textContent.trim()) { node = el.childNodes[i]; break; }
        }
        if (node) node.textContent = dict[key];
        else el.appendChild(document.createTextNode(dict[key]));
      } else {
        el.innerHTML = dict[key];
      }
    });
    LANGS.forEach(function (l) { if (l.code === lang) btn.querySelector('.lang-code').textContent = l.label; });
    menu.querySelectorAll('button').forEach(function (b) {
      b.setAttribute('aria-checked', b.dataset.lang === lang ? 'true' : 'false');
      b.classList.toggle('active', b.dataset.lang === lang);
    });
    try { localStorage.setItem('bitchord-lang', lang); } catch (e) {}
  }

  function build() {
    var wrap = document.createElement('div');
    wrap.className = 'lang-switch';
    btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'lang-btn';
    btn.setAttribute('aria-haspopup', 'menu');
    btn.setAttribute('aria-expanded', 'false');
    btn.setAttribute('aria-label', 'Language / Idioma');
    btn.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3c2.5 2.6 3.9 5.7 3.9 9S14.5 18.4 12 21c-2.5-2.6-3.9-5.7-3.9-9S9.5 5.6 12 3z"/></svg><span class="lang-code">EN</span>';
    menu = document.createElement('div');
    menu.className = 'lang-menu';
    menu.setAttribute('role', 'menu');
    LANGS.forEach(function (l) {
      var item = document.createElement('button');
      item.type = 'button';
      item.setAttribute('role', 'menuitemradio');
      item.dataset.lang = l.code;
      item.textContent = l.name;
      item.addEventListener('click', function () { apply(l.code); close(); });
      menu.appendChild(item);
    });
    wrap.appendChild(menu);
    wrap.appendChild(btn);
    document.body.appendChild(wrap);

    function close() {
      wrap.classList.remove('open');
      btn.setAttribute('aria-expanded', 'false');
    }
    btn.addEventListener('click', function (ev) {
      ev.stopPropagation();
      var open = wrap.classList.toggle('open');
      btn.setAttribute('aria-expanded', open ? 'true' : 'false');
    });
    document.addEventListener('click', function (ev) {
      if (!wrap.contains(ev.target)) close();
    });
    document.addEventListener('keydown', function (ev) {
      if (ev.key === 'Escape') close();
    });
    // Balanced headline (no lone word on the last line) + Obtainium button
    // whose config already carries the package id, so Obtainium does not
    // ask to download the APK just to identify the app.
    var style = document.createElement('style');
    style.textContent = 'h1{text-wrap:balance}' +
      '@media (max-width:480px){h1{font-size:clamp(1.15rem,5.6vw,1.35rem);line-height:1.35}}' +
      '.dl{flex-direction:column;align-items:center;gap:10px}' +
      '.btn.obtainium{font-size:.85rem;padding:8px 16px;gap:7px}' +
      '.btn.obtainium svg{width:18px;height:17px}';
    document.head.appendChild(style);
    var dl = document.querySelector('.dl');
    if (dl && !dl.querySelector('[data-i18n="obtainium"]')) {
      var ob = document.createElement('a');
      ob.className = 'btn ghost obtainium';
      ob.href = 'https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.music.bitchord.karaoke%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fd-milkm4n%2FBitChord-Plus%22%2C%22author%22%3A%22d-milkm4n%22%2C%22name%22%3A%22BitChord%20%2B%22%7D';
      ob.setAttribute('data-i18n', 'obtainium');
      ob.setAttribute('data-i18n-text', '');
      // Official Obtainium icon (ImranR98/Obtainium assets/graphics/icon.svg),
      // exact path and gradient, viewBox cropped to the glyph.
      ob.innerHTML = '<svg viewBox="38 44 62 57" aria-hidden="true"><defs><linearGradient id="obg1"><stop style="stop-color:#9b58dc" offset="0"/><stop style="stop-color:#321c92" offset="1"/></linearGradient><linearGradient href="#obg1" id="obg2" x1="76.787094" y1="113.40435" x2="110.68458" y2="152.48038" gradientUnits="userSpaceOnUse" gradientTransform="translate(-0.04012535,0.02025786)"/></defs><g transform="translate(-30.394373,-54.680428)"><path style="fill:url(#obg2)" d="m 109.8808,153.22596 c -0.73146,-0.38777 -5.00657,-2.75679 -25.032416,-13.87149 -5.57273,-3.09297 -10.93823,-6.06723 -11.92332,-6.60948 -2.23728,-1.23152 -2.58105,-1.53456 -2.58105,-2.27528 0,-0.3879 0.89293,-2.87231 2.98561,-8.30689 1.64209,-4.2644 3.09426,-8.0014 3.22705,-8.30444 0.3024,-0.69008 0.78972,-1.27621 1.26573,-1.52236 0.44558,-0.23042 11.58052,-4.29685 12.14814,-4.43644 0.61355,-0.1509 1.1428,0.13977 1.45487,0.79901 0.14976,0.31638 0.77213,1.94934 1.38303,3.6288 0.6109,1.67945 1.52036,4.16275 2.02104,5.51844 1.14709,3.10604 1.18992,3.54589 0.3912,4.01771 -0.2117,0.12505 -1.58874,0.66539 -3.06009,1.20075 -1.47136,0.53536 -2.87533,1.08982 -3.11993,1.23213 -0.56422,0.32826 -0.64913,0.83523 -0.20815,1.24273 0.17523,0.16193 3.00434,1.77571 6.28691,3.58618 9.174936,5.06035 8.665596,4.83136 9.277626,4.17097 0.29987,-0.32356 5.78141,-14.266 6.09596,-15.50521 0.1344,-0.5295 0.11969,-0.60308 -0.16695,-0.83519 -0.39165,-0.31714 -0.335,-0.33071 -3.93797,0.9431 -3.56937,1.26192 -3.90926,1.28864 -4.38744,0.34488 -0.25108,-0.49556 -4.095796,-11.05481 -4.334456,-11.90432 -0.15438,-0.5495 0.0344,-1.0717 0.49701,-1.37482 0.19228,-0.12598 2.990116,-1.19935 6.217406,-2.38526 4.78924,-1.75986 6.0081,-2.15842 6.63117,-2.16837 0.8037,-0.0128 0.90917,0.0424 15.64514,8.19599 1.02104,0.56495 1.56579,1.15961 1.56579,1.70925 0,0.21814 -3.6538,9.91011 -8.11957,21.53771 -6.2982,16.39877 -8.19916,21.21114 -8.4744,21.45338 -0.46789,0.41179 -0.8512,0.39392 -1.74794,-0.0815 z"/></g></svg>Add to Obtainium';
      dl.appendChild(ob);
    }
    apply(initialLang());
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', build);
  else build();
})();
