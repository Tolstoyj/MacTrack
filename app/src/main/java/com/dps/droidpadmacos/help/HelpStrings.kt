package com.dps.droidpadmacos.help

object HelpStrings {
    enum class Language(val code: String, val displayName: String) {
        ENGLISH("en", "English"), SPANISH("es", "Español"), FRENCH("fr", "Français"),
        GERMAN("de", "Deutsch"), CHINESE("zh", "中文"), JAPANESE("ja", "日本語"),
        KOREAN("ko", "한국어"), PORTUGUESE("pt", "Português"), RUSSIAN("ru", "Русский"),
        ARABIC("ar", "العربية"), HINDI("hi", "हिन्दी")
    }

    data class Topic(val title: String, val body: String)
    data class Guide(val title: String, val search: String, val noResults: String, val topics: List<Topic>)

    fun getHelpContent(language: Language): Guide = when (language) {
        Language.ENGLISH -> Guide("DroidPad guide", "Search the guide", "No matching topics", listOf(
            Topic("Pair with a Mac", "Tap Pair with Mac and allow nearby device access and Bluetooth visibility. On the Mac, open System Settings → Bluetooth. Under Nearby Devices, choose the Bluetooth name shown on your phone and click Connect. Confirm pairing if asked."),
            Topic("Reconnect or retry", "Tap Reconnect for your last Mac or choose another under Saved Macs. If the pairing timer expires, start pairing again. The trackpad opens when the connection succeeds."),
            Topic("Move and click", "Slide one finger to move, tap to click, or hold and drag to select. Slide two fingers to scroll or tap with two fingers to right-click. To drag with a button, hold Left click while you slide another finger on the pad."),
            Topic("Keyboard and Mac controls", "The keyboard button opens shortcuts and keyboard layouts. The sliders button opens volume, brightness and playback controls. The three-dot menu offers pointer modes supported by your phone."),
            Topic("Battery and permissions", "You can pair with the default battery settings. For optional adjustments, open Settings → Connection and power → App permissions and battery settings.")
        ))
        Language.SPANISH -> Guide("Guía de DroidPad", "Buscar en la guía", "No hay temas coincidentes", listOf(
            Topic("Enlazar con un Mac", "Pulsa «Pair with Mac» y permite el acceso a dispositivos cercanos y la visibilidad Bluetooth. En el Mac, abre Ajustes del Sistema → Bluetooth. En Dispositivos cercanos, elige el nombre Bluetooth que muestra el teléfono y pulsa Conectar. Confirma el enlace si se solicita."),
            Topic("Volver a conectar", "Pulsa «Reconnect» para el último Mac o selecciona otro en «Saved Macs». Si se agota el tiempo, vuelve a iniciar el enlace. El panel táctil se abre cuando se conecta."),
            Topic("Mover y hacer clic", "Desliza un dedo para mover el puntero, toca para hacer clic o mantén pulsado y arrastra para seleccionar. Desliza dos dedos para desplazarte o toca con dos dedos para hacer clic derecho. Para arrastrar, mantén «Left click» y mueve otro dedo sobre el panel."),
            Topic("Teclado y controles del Mac", "El botón del teclado abre los atajos y las distribuciones del teclado. El de los deslizadores abre el volumen, el brillo y la reproducción. El menú de tres puntos muestra los modos de puntero compatibles."),
            Topic("Batería y permisos", "Puedes enlazar con los ajustes de batería predeterminados. Para cambiarlos, abre «Settings → Connection and power → App permissions and battery settings».")
        ))
        Language.FRENCH -> Guide("Guide DroidPad", "Rechercher dans le guide", "Aucun sujet trouvé", listOf(
            Topic("Jumeler un Mac", "Touchez « Pair with Mac » et autorisez l’accès aux appareils à proximité ainsi que la visibilité Bluetooth. Sur le Mac, ouvrez Réglages Système → Bluetooth. Dans Appareils à proximité, sélectionnez le nom Bluetooth affiché sur le téléphone et cliquez sur Connecter. Confirmez le jumelage si nécessaire."),
            Topic("Se reconnecter", "Touchez « Reconnect » pour le dernier Mac ou choisissez-en un autre dans « Saved Macs ». Si le délai expire, relancez le jumelage. Le pavé tactile s’ouvre dès que la connexion est établie."),
            Topic("Pointer et cliquer", "Glissez un doigt pour déplacer le pointeur, touchez pour cliquer ou maintenez puis glissez pour sélectionner. Glissez deux doigts pour faire défiler ou touchez avec deux doigts pour un clic droit. Pour faire glisser, maintenez « Left click » et déplacez un autre doigt sur le pavé."),
            Topic("Clavier et commandes du Mac", "Le bouton du clavier ouvre les raccourcis et les dispositions. Celui des curseurs donne accès au volume, à la luminosité et à la lecture. Le menu à trois points affiche les modes de pointage disponibles."),
            Topic("Batterie et autorisations", "Les réglages de batterie par défaut permettent le jumelage. Pour les modifier, ouvrez « Settings → Connection and power → App permissions and battery settings ».")
        ))
        Language.GERMAN -> Guide("DroidPad-Hilfe", "Hilfe durchsuchen", "Keine passenden Themen", listOf(
            Topic("Mit einem Mac koppeln", "Tippe auf „Pair with Mac“ und erlaube den Zugriff auf Geräte in der Nähe sowie die Bluetooth-Sichtbarkeit. Öffne auf dem Mac Systemeinstellungen → Bluetooth. Wähle unter Geräte in der Nähe den auf dem Telefon angezeigten Bluetooth-Namen und klicke auf Verbinden. Bestätige bei Bedarf die Kopplung."),
            Topic("Erneut verbinden", "Tippe für den letzten Mac auf „Reconnect“ oder wähle unter „Saved Macs“ einen anderen aus. Nach Ablauf der Zeit kannst du die Kopplung erneut starten. Bei erfolgreicher Verbindung öffnet sich das Trackpad."),
            Topic("Zeigen und klicken", "Bewege den Zeiger mit einem Finger. Tippe für einen Klick oder halte den Finger gedrückt und ziehe zum Markieren. Streiche mit zwei Fingern zum Scrollen oder tippe mit zwei Fingern für einen Rechtsklick. Zum Ziehen halte „Left click“ gedrückt und bewege einen anderen Finger auf dem Trackpad."),
            Topic("Tastatur und Mac-Steuerung", "Das Tastatursymbol öffnet Kurzbefehle und Tastaturlayouts. Über das Reglersymbol steuerst du Lautstärke, Helligkeit und Wiedergabe. Im Dreipunktmenü stehen die unterstützten Zeigermodi."),
            Topic("Akku und Berechtigungen", "Zum Koppeln genügen die Standard-Akkueinstellungen. Änderungen sind über „Settings → Connection and power → App permissions and battery settings“ möglich.")
        ))
        Language.CHINESE -> Guide("DroidPad 使用指南", "搜索指南", "没有匹配的主题", listOf(
            Topic("与 Mac 配对", "轻点“Pair with Mac”，允许访问附近设备，并允许手机通过蓝牙被发现。在 Mac 上打开“系统设置 → 蓝牙”，在“附近的设备”中选择手机上显示的蓝牙名称，然后点按“连接”。如有提示，请确认配对。"),
            Topic("重新连接", "轻点“Reconnect”可连接上次使用的 Mac，也可在“Saved Macs”中选择其他 Mac。倒计时结束后，可以重新开始配对。连接成功后会自动打开触控板。"),
            Topic("移动与点按", "单指滑动可移动指针，轻点可单击，按住并拖动可选择。双指滑动可滚动，双指轻点可右键单击。按住“Left click”并在触控板上滑动另一根手指即可拖动。"),
            Topic("键盘和 Mac 控制", "轻点键盘按钮可打开快捷键和键盘布局。滑块按钮可调节音量、亮度和媒体播放。三点菜单列出了手机支持的指针模式。"),
            Topic("电池和权限", "默认电池设置即可完成配对。如需调整，请打开“Settings → Connection and power → App permissions and battery settings”。")
        ))
        Language.JAPANESE -> Guide("DroidPad ガイド", "ガイド内を検索", "該当する項目がありません", listOf(
            Topic("Mac とペアリングする", "「Pair with Mac」をタップし、付近のデバイスへのアクセスと Bluetooth での検出を許可します。Mac で「システム設定 → Bluetooth」を開き、「近くのデバイス」からスマートフォンに表示された Bluetooth 名を選んで「接続」をクリックします。確認画面が出たら承認します。"),
            Topic("再接続する", "「Reconnect」で前回の Mac に再接続するか、「Saved Macs」で別の Mac を選びます。時間切れになった場合は、もう一度ペアリングを始めます。接続するとトラックパッドが開きます。"),
            Topic("移動とクリック", "指 1 本でなぞるとポインタが動き、タップでクリック、長押ししてドラッグすると選択できます。指 2 本でなぞるとスクロール、2 本でタップすると右クリックになります。「Left click」を押しながら別の指でなぞるとドラッグできます。"),
            Topic("キーボードと Mac の操作", "キーボードボタンからショートカットと配列を選べます。スライダーボタンで音量、明るさ、再生を操作できます。縦三点メニューには端末が対応するポインタモードが表示されます。"),
            Topic("バッテリーと権限", "初期のバッテリー設定でペアリングできます。変更する場合は「Settings → Connection and power → App permissions and battery settings」を開きます。")
        ))
        Language.KOREAN -> Guide("DroidPad 사용 안내", "안내 검색", "일치하는 항목이 없습니다", listOf(
            Topic("Mac과 페어링", "‘Pair with Mac’을 누르고 주변 기기 접근과 블루투스 검색을 허용하세요. Mac에서 시스템 설정 → Bluetooth를 열고 주변 기기에서 휴대전화에 표시된 블루투스 이름을 선택한 뒤 연결을 누르세요. 확인 요청이 나타나면 승인하세요."),
            Topic("다시 연결", "마지막으로 사용한 Mac은 ‘Reconnect’를 누르고 다른 Mac은 ‘Saved Macs’에서 선택하세요. 제한 시간이 끝나면 페어링을 다시 시작할 수 있습니다. 연결되면 트랙패드가 열립니다."),
            Topic("포인터와 클릭", "한 손가락으로 밀어 포인터를 옮기고, 탭하여 클릭하거나 길게 눌러 드래그하세요. 두 손가락으로 밀면 스크롤되고 두 손가락으로 탭하면 오른쪽 클릭됩니다. ‘Left click’을 누른 채 다른 손가락을 움직여 드래그할 수도 있습니다."),
            Topic("키보드 및 Mac 제어", "키보드 버튼으로 단축키와 키보드 배열을 엽니다. 슬라이더 버튼으로 음량, 밝기, 재생을 조절합니다. 점 세 개 메뉴에서 휴대전화가 지원하는 포인터 모드를 선택하세요."),
            Topic("배터리 및 권한", "기본 배터리 설정으로 페어링할 수 있습니다. 설정을 바꾸려면 ‘Settings → Connection and power → App permissions and battery settings’를 여세요.")
        ))
        Language.PORTUGUESE -> Guide("Guia do DroidPad", "Pesquisar no guia", "Nenhum tópico encontrado", listOf(
            Topic("Emparelhar com um Mac", "Toque em “Pair with Mac” e permita o acesso a dispositivos próximos e a visibilidade Bluetooth. No Mac, abra Ajustes do Sistema → Bluetooth. Em dispositivos próximos, escolha o nome Bluetooth exibido no telefone e clique em Conectar. Confirme o emparelhamento se solicitado."),
            Topic("Reconectar", "Toque em “Reconnect” para o último Mac ou escolha outro em “Saved Macs”. Se o tempo acabar, inicie o emparelhamento novamente. O trackpad abre quando a conexão é estabelecida."),
            Topic("Mover e clicar", "Deslize um dedo para mover o ponteiro. Toque para clicar ou mantenha pressionado e arraste para selecionar. Deslize dois dedos para rolar ou toque com dois dedos para clicar com o botão direito. Para arrastar, segure “Left click” e mova outro dedo no trackpad."),
            Topic("Teclado e controles do Mac", "O botão do teclado abre os atalhos e os layouts. O botão dos controles deslizantes ajusta volume, brilho e reprodução. No menu de três pontos, escolha um modo de ponteiro compatível com o telefone."),
            Topic("Bateria e permissões", "Você pode emparelhar com as configurações padrão de bateria. Para ajustá-las, abra “Settings → Connection and power → App permissions and battery settings”.")
        ))
        Language.RUSSIAN -> Guide("Справка DroidPad", "Поиск по справке", "Темы не найдены", listOf(
            Topic("Создать пару с Mac", "Нажмите «Pair with Mac», разрешите доступ к устройствам поблизости и видимость по Bluetooth. На Mac откройте «Системные настройки → Bluetooth». Среди устройств поблизости выберите имя Bluetooth, указанное на телефоне, и нажмите «Подключить». При необходимости подтвердите создание пары."),
            Topic("Подключиться снова", "Нажмите «Reconnect» для последнего Mac или выберите другой в разделе «Saved Macs». Если время истекло, начните создание пары заново. После подключения откроется трекпад."),
            Topic("Указатель и нажатия", "Ведите одним пальцем для перемещения указателя. Коснитесь для щелчка или удерживайте и тяните для выделения. Проведите двумя пальцами для прокрутки, коснитесь двумя пальцами для правого щелчка. Для перетаскивания удерживайте «Left click» и перемещайте другой палец по трекпаду."),
            Topic("Клавиатура и управление Mac", "Кнопка клавиатуры открывает сочетания клавиш и раскладки. Кнопка с ползунками открывает настройки громкости, яркости и воспроизведения. В меню с тремя точками доступны режимы указателя, поддерживаемые телефоном."),
            Topic("Батарея и разрешения", "Для создания пары подходят обычные настройки батареи. Для их изменения откройте «Settings → Connection and power → App permissions and battery settings».")
        ))
        Language.ARABIC -> Guide("دليل DroidPad", "البحث في الدليل", "لا توجد مواضيع مطابقة", listOf(
            Topic("الإقران مع Mac", "اضغط على «Pair with Mac» واسمح بالوصول إلى الأجهزة القريبة وبإمكانية اكتشاف الهاتف عبر Bluetooth. على Mac، افتح إعدادات النظام ثم Bluetooth. من الأجهزة القريبة، اختر اسم Bluetooth الظاهر على الهاتف واضغط على اتصال. أكّد الإقران إذا طُلب منك ذلك."),
            Topic("إعادة الاتصال", "اضغط على «Reconnect» للاتصال بآخر جهاز Mac أو اختر جهازًا آخر ضمن «Saved Macs». إذا انتهت المهلة، يمكنك بدء الإقران من جديد. تفتح لوحة التعقب عند نجاح الاتصال."),
            Topic("تحريك المؤشر والنقر", "حرّك إصبعًا واحدًا لتحريك المؤشر، وانقر للنقر العادي أو اضغط مطوّلًا واسحب للتحديد. اسحب بإصبعين للتمرير أو انقر بإصبعين للنقر بالزر الأيمن. للسحب، استمر في ضغط «Left click» وحرّك إصبعًا آخر على لوحة التعقب."),
            Topic("لوحة المفاتيح وأدوات Mac", "يفتح زر لوحة المفاتيح الاختصارات وتخطيطات المفاتيح. ويفتح زر أشرطة التمرير أدوات الصوت والسطوع والتشغيل. تعرض قائمة النقاط الثلاث أوضاع المؤشر التي يدعمها هاتفك."),
            Topic("البطارية والأذونات", "يمكنك الإقران باستخدام إعدادات البطارية الافتراضية. لتعديلها، افتح «Settings → Connection and power → App permissions and battery settings».")
        ))
        Language.HINDI -> Guide("DroidPad सहायता", "सहायता में खोजें", "कोई विषय नहीं मिला", listOf(
            Topic("Mac से पेयर करें", "«Pair with Mac» दबाएँ और आस-पास के डिवाइस का ऐक्सेस तथा Bluetooth से फ़ोन ढूँढने की अनुमति दें। Mac पर सिस्टम सेटिंग्ज़ → Bluetooth खोलें। आस-पास के डिवाइस में फ़ोन पर दिखाया गया Bluetooth नाम चुनें और कनेक्ट दबाएँ। पूछे जाने पर पेयरिंग की पुष्टि करें।"),
            Topic("दोबारा कनेक्ट करें", "पिछले Mac के लिए «Reconnect» दबाएँ या «Saved Macs» में दूसरा Mac चुनें। समय समाप्त हो जाए तो फिर से पेयरिंग शुरू करें। कनेक्ट होते ही ट्रैकपैड खुल जाता है।"),
            Topic("पॉइंटर चलाएँ और क्लिक करें", "पॉइंटर चलाने के लिए एक उँगली सरकाएँ। क्लिक के लिए टैप करें, या चयन के लिए दबाकर खींचें। स्क्रॉल करने के लिए दो उँगलियाँ सरकाएँ और राइट क्लिक के लिए दो उँगलियों से टैप करें। ड्रैग करने के लिए «Left click» दबाए रखें और दूसरी उँगली ट्रैकपैड पर सरकाएँ।"),
            Topic("कीबोर्ड और Mac के नियंत्रण", "कीबोर्ड बटन से शॉर्टकट और कीबोर्ड लेआउट खुलते हैं। स्लाइडर बटन से आवाज़, चमक और प्लेबैक नियंत्रित करें। तीन बिंदुओं वाले मेन्यू में आपके फ़ोन के उपलब्ध पॉइंटर मोड दिखते हैं।"),
            Topic("बैटरी और अनुमतियाँ", "पेयरिंग के लिए सामान्य बैटरी सेटिंग्ज़ पर्याप्त हैं। बदलाव के लिए «Settings → Connection and power → App permissions and battery settings» खोलें।")
        ))
    }
}
