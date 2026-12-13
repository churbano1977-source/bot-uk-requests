theme: /

    state: newNode_77
        GoogleSheets:
            operationType = readDataFromCells
            integrationId = YOUR_INTEGRATION_ID
            spreadsheetId = 1TMHJS1dBdTp_fFEfquPMxXyA1vK2RZIpJAaYjMordJ0
            sheetName = Информация
            body = [{"varName":"companyName","cell":"A2"},{"varName":"contactPhones","cell":"B2"},{"varName":"city","cell":"C3"},{"varName":"cityCode","cell":"D2"},{"varName":"dispatchEmail","cell":"E2"}]
            okState = /newNode_4
            errorState = /newNode_4

    state: newNode_4
        image: URL_ВАШЕГО_ЛОГОТИПА
        script:
            // === ИНИЦИАЛИЗАЦИЯ: ПОЛНЫЙ КОНФИГ ===
            // ============================================================
            //--Кнопки---
            $session.button_main = [
              "🚨 Авария", /* -> $session.button_fist*/
              "🔧 Неисправность", /* -> $session.button_second*/
              "🏠 Дом",
              "📄 Начисления"
            ];
            $session.button_fist = [
              "💧 Водопровод",
              "⚡ Нет света",
              "🏢️ Застрял лифт",
              "🚽 Канализация",
              "🔥 Нет отопления"
            ];
            $session.button_second = [
              "🔧 Сантехники",
              "🔨 Ремонт дома",
              "⚡ Электрики",
              "🏢 Лифтеры"
            ];
            $session.button_final = [
              "Да, отправить",
              "Нет, я подумаю",
              "Нет, я хочу её переписать"
            ];
            $session.button_proof = [
              "Да, в начало",
              "Нет, отправить"
            ];
            // ---- Счётчики ----
            $session.violations = 0;          // мат
            $session.char_count = 0;          // посторонние символы/раскладка
            $session.short_count = 0;         // слишком короткий ввод
            $session.phoneAttempts = 0;       // ошибки ввода телефона
            $session.nameAttempts = 0;        // ошибки ввода фамилии
            $session.addressAttempts = 0;     // ошибки ввода адреса
            $session.long_count = 0;          // слишком длинное описание
            $session.smsNocount = 0;          // счетчик попыток отправить смс
            $session.stale_count = 0;         // Счётчик случайных нажатий кнопок прошлых меню
            $session.staleButton = false;
            // ---- Флаги ----
            $session.status_phone = false;
            $session.status_email = false;
            $session.valid = false;
            $session.profanity = false;
            $session.tooLong = false;
            $session.tooShort = false;
            $session.bad_chars = false;
            $session.configOk = false;        // конфиг из таблицы прочитан (или дубль подставлен)
            $session.saveOk = false;          // заявка записана в таблицу
            // ---- Общий контракт проверок ----
            $session.sessionOver = false;     // сессия закрыта (лимит попыток превышен где-то)
            $session.replyText = "";          // единая фраза для экрана переспроса/прощания
            $session.attemptLimit = 3;        // единый лимит попыток на все поля
            // ---- Режим смайлов ----
            $session.emoji_mode = "strip";
            // ---- Поля заявки ----
            $session.address = "";
            $session.problem = "";
            $session.name = "";
            $session.phone = "";
            $session.phoneErrorType = "";     // symbols | short | long | format
            // ---- Приоритет ----
            $session.name_priority = "";
            $session.priority = 3;
            $session.post_priority = "OFF";
            // ============================================================
            // === КОНФИГ КОМПАНИИ: ЛИСТ «ИНФОРМАЦИЯ» + ДУБЛИ ===
            // ============================================================
            // Переменные $session.companyName, $session.contactPhones, $session.city, $session.cityCode,
            // $session.dispatchEmail приходят из блока «Google Таблицы» ДО этого кода.
            // Ниже — запасные значения, если таблица недоступна.
            var fallbackName       = "Управляющая компания \"Демо\"";
            var fallbackPhones     = "8XXXXXXXXXX 8XXXXXXXXXX";
            var fallbackEmail      = "dispatcher@example.com";
            var fallbackCode       = "83147";
            var fallbackCity       = "Арзамас";
            $session.servis = "Извините, сервис временно недоступен, попробуйте позже.";
            $session.companyName   = String($session.companyName   || "").trim() || fallbackName;
            $session.contactPhones = String($session.contactPhones || "").trim() || fallbackPhones;
            $session.dispatchEmail = String($session.dispatchEmail || "").trim() || fallbackEmail;
            $session.city          = String($session.city          || "").trim() || fallbackCity;
            // ---- Нормализация кода города ----
            // Из таблицы может прийти «883147» (с 8) или «83147» — приводим к чистому виду
            var code = String($session.cityCode || "").replace(/[^\d]/g, "");
            if (code.length === 6 && code.charAt(0) === "8") {
                code = code.slice(1);
            }
            if (!code) {
                code = fallbackCode;
            }
            $session.cityCode = code;
            // ---- Длина местного номера: 10 цифр минус код ----
            // Арзамас: 83147 (5 цифр) -> местный 5; Москва: 495 (3) -> местный 7
            $session.localDigits = code ? (10 - code.length) : 5;
            // ---- Разбор списка контактных телефонов из ячейки ----
            // (разделитель — любой нецифровой символ: пробел, запятая, перенос строки)
            var rawPhones = String($session.contactPhones).replace(/[^\d]/g, " ");
            var phones = rawPhones.split(/\s+/).filter(function(p) { return p.length >= 10; });
            // Нормализуем каждый номер к формату 8XXXXXXXXXX
            for (var i = 0; i < phones.length; i++) {
                var p = phones[i];
                if (p.length === 11 && p.charAt(0) === "7") { p = "8" + p.slice(1); }
                if (p.length === 10) { p = "8" + p; }
                phones[i] = p;
            }
            $session.contactPhoneList = phones;   // весь список номеров
            // Для текстов пользователю выбираем первый мобильный (8 9XX...)
            $session.dispatchPhone = "";
            for (var i = 0; i < phones.length; i++) {
                if (phones[i].charAt(1) === "9") { $session.dispatchPhone = phones[i]; break; }
            }
            if (!$session.dispatchPhone && phones.length) { $session.dispatchPhone = phones[0]; }
            // ---- Флаг: конфиг готов? ----
            $session.configOk = !!($session.companyName && $session.city && $session.cityCode && $session.dispatchPhone);
            // ============================================================
            // === АВАРИЙНЫЕ КАНАЛЫ (если таблица не сработала) ===
            // === Служебные контакты — в таблицу НЕ вносим:            ===
            // === при отказе таблицы читать их было бы неоткуда        ===
            // ============================================================
            var fallbackAlarmPhone = "8XXXXXXXXXX";      // директор / дежурный
            var fallbackAlarmEmail = "director@example.com"; // его почта
            $session.alarmPhone = fallbackAlarmPhone;
            $session.alarmEmail = fallbackAlarmEmail;
            $session.canAlarmSms   = String($session.alarmPhone).length === 11;
            $session.canAlarmEmail = String($session.alarmEmail).indexOf("@") > 0;
            $session.allButtons = $session.button_main.concat($session.button_fist, $session.button_second, $session.button_final, $session.button_proof); // общий массив кнопок для проверки случайного нажатия
            // ============================================================
            // === ОТВЕТЫ: МАТ ===
            // ============================================================
            $session.mat_texts = [
              "Пожалуйста, давайте без нецензурной лексики!",
              "Не надо материться, я не принимаю такое общение!",
              "Я не буду обсуждать ваши проблемы в подобном тоне. Свяжитесь, пожалуйста, с диспетчерской напрямую. До свидания"
            ];
            $session.matReply = "";
            // ============================================================
            // === ОТВЕТЫ: ПОСТОРОННИЕ СИМВОЛЫ ===
            // ============================================================
            $session.char_texts = [
              "Пожалуйста, пишите русскими буквами. Символы и другие алфавиты я не понимаю",
              "Я Вам повторяю: символы я не понимаю, понимаю только русский и латинский алфавит. Будьте, пожалуйста, внимательны при вводе",
              "Пожалуйста, установите правильную раскладку клавиатуры и возвращайтесь. До свидания"
            ];
            $session.badcharsReply = "";
            // ============================================================
            // === ОТВЕТЫ: СЛИШКОМ КОРОТКО ===
            // ============================================================
            $session.short_texts = [
              "Не понимаю, о чём речь. Напишите, пожалуйста, подробнее — хотя бы пару слов.",
              "Это слишком коротко, я не могу зафиксировать суть. Опишите проблему в 2–3 предложениях.",
              "К сожалению, я не смогу обработать такой короткий ввод. Пожалуйста, позвоните в диспетчерскую. До свидания."
            ];
            $session.shortReply = "";
            // ============================================================
            // === ПОДСКАЗКИ: МАССИВЫ ИЗ ТРЁХ ФРАЗ ===
            // === (1-я — мягкая, 2-я — повторное предупреждение,       ===
            // ===  3-я — прощание со «До свидания») ===
            // ============================================================
            // ---- Описание заявки слишком длинное ----
            $session.long_texts = [
                "Опишите, пожалуйста, короче — суть проблемы в паре предложений.",
                "Я уже просил(а) кратко — напишите, пожалуйста, суть проблемы в 2–3 предложениях, так заявка обработается быстрее.",
                "Вы снова пишете слишком длинно. Увы, мне не обработать такой объём. Пожалуйста, позвоните в диспетчерскую. До свидания."
            ];
            // ---- Фамилия слишком длинная ----
            $session.long_name_texts = [
                "Похоже, Вы ошиблись при вводе — фамилия слишком длинная. Повторите, пожалуйста, ввод.",
                "Снова очень длинная фамилия — проверьте, пожалуйста, написание и введите ещё раз.",
                "Ваша фамилия в третий раз введена слишком длинно. Похоже на ошибку. Пожалуйста, позвоните в диспетчерскую. До свидания."
            ];
            // ---- Адрес: недопустимые символы / опечатка ----
            $session.invalidchars_texts = [
                "Похоже, в адресе опечатка — проверьте, пожалуйста, написание и отправьте ещё раз.",
                "В адресе снова неопознанные символы. Будьте, пожалуйста, внимательнее — напишите адрес ещё раз.",
                "Адрес трижды введён с ошибками. Мне не удаётся его распознать. Пожалуйста, позвоните в диспетчерскую. До свидания."
            ];
            // ---- Адрес слишком длинный ----
            $session.long_address_texts = [
                "Вы, наверное, ошиблись при вводе — ваш адрес слишком длинный. Повторите, пожалуйста, ввод.",
                "Адрес снова очень длинный — проверьте, пожалуйста, написание и введите ещё раз.",
                "Адрес в третий раз введён слишком длинно. Похоже на ошибку. Пожалуйста, позвоните в диспетчерскую. До свидания."
            ];
            $session.phone_symbols_texts = [
                "Извините, в номере не должно быть букв и слов. Номера телефонов с буквами вывели из обращения ещё в прошлом веке. Пожалуйста, введите только цифры.",
                "В номере снова видны буквы. Номер телефона состоит только из цифр — например, 89091234567."
            ];
            $session.phone_short_texts = [
                "Похоже, номер неполный — не хватает цифр. Для мобильного нужно 11 цифр (начиная с 8), для городского достаточно %D% цифр — остальное система подставит сама.",
                "Опять не хватает цифр. Если это мобильный — введите все 11 цифр, начиная с 8. Если городской — достаточно %D% цифр."
            ];
            $session.phone_long_texts = [
                "В номере слишком много цифр. Пожалуйста, проверьте и введите корректный номер.",
                "Цифр снова больше, чем нужно: мобильный — ровно 11, городской — %D%. Проверьте и введите заново."
            ];
            $session.phone_format_texts = [
                "Не удалось распознать формат номера. Если это городской номер — введите %D% цифр, если мобильный — подойдёт формат 8XXXXXXXXXX.",
                "Формат снова не распознан. Напомню: мобильный — 11 цифр через 8 (например, 89091234567), городской — %D% цифр."
            ];
            // Ответы на нажатие кнопок из прошлых меню: 1-е нажатие — пояснение, 2-е — предупреждение, 3-е — прощание
            $session.stale_texts = [
              "Похоже, вы нажали кнопку из уже пройденного шага — она больше не активна. Продолжите текущий ввод.",
              "Вы снова нажали кнопку из уже пройденного шага. Прошлые кнопки не работают, продолжите, пожалуйста, текущий ввод.",
              "Вы в третий раз нажали кнопку из уже пройденного шага. Похоже, сейчас бот Вам не нужен. Возвращайтесь, когда будет удобно. До свидания."
            ];
            $session.staleReply = "";
            // Общая фраза завершения — одна на все типы ошибок телефона
            $session.phoneBye = "Похоже, с номером пока не получается — вы трижды ввели его с ошибкой. До свидания, возвращайтесь, когда будет удобно.";
            // ============================================================
            // === СПИСКИ МАТА ===
            // ============================================================
            $session.badCyr = ["бля", "хуе", "хуй", "хуи", "пизд", "еба", "еби", "ебли", "ебла", "ебуч","гандон"];
            $session.badLat = ["bly", "blya", "hui", "huy", "huje", "hue", "xyu",
                       "pizd", "pizdec", "pizda", "eba", "ebi","ebat", "ebal",
                       "ebuch", "gandon"];
            // ============================================================
            // === СЛОВАРЬ СМАЙЛОВ ===
            // ============================================================
            $session.emoji_dict = [
              ["\uD83D\uDE02|\uD83E\uDD23", "смех"],
              ["\uD83D\uDE4F", "спасибо"],
              ["\uD83D\uDCA7", "капли"],
              ["\uD83D\uDD25", "огонь"],
              ["\uD83D\uDE42|\uD83D\uDE0A", "улыбка"],
              ["\uD83D\uDE22|\uD83D\uDE2D", "огорчение"],
              ["\uD83D\uDE20|\uD83D\uDE21|\uD83D\uDE24", "недовольство"],
              ["\uD83D\uDE2E|\uD83D\uDE32", "удивление"],
              ["\uD83D\uDC4D", "одобряю"],
              ["\uD83D\uDC4E", "не одобряю"],
              ["\u26A0", "внимание"],
              ["\uD83D\uDEA7", "ремонт"],
              ["\uD83D\uDE80", "срочно"],
              ["\uD83D\uDCDE", "звонок"]
            ];
        script:
            // === ПРИВЕТСТВИЕ: СЛУЧАЙНЫЙ ВЫБОР ===
            // ============================================================
            // ---- Красивый формат номера: 8XXXXXXXXXX -> 8 831 473-65-12 ----
            function formatPhone(p) {
                p = String(p);
                if (p.length !== 11) { return p; }
                return p.charAt(0) + " " + p.slice(1, 4) + " " +
                       p.slice(4, 7) + "-" + p.slice(7, 9) + "-" + p.slice(9);
            }
            // ---- Собираем строку телефонов для приветствия ----
            var greetingPhones = "";
            for (var i = 0; i < $session.contactPhoneList.length; i++) {
                if (greetingPhones) { greetingPhones += "\n "; }
                greetingPhones += formatPhone($session.contactPhoneList[i]);
            }
            // ---- Строка с городом и телефонами (одна на все варианты) ----
            var contactLine = "📍 г." + $session.city + "\n Телефон диспетчерской:\n " + greetingPhones;
            var greetings = [
                "Здравствуйте! 👋\nЭто " + $session.companyName + ".\nРасскажите, пожалуйста, какая у вас проблема?\nВыберите категорию 👇\n\n" + contactLine + "\n\nПишите текстом — стикеры и голосовые сообщения я, к сожалению, не понимаю.",
                "Добрый день! 😊\nВас приветствует " + $session.companyName + ".\nЧем можем помочь? Расскажите про проблему — и мы сразу возьмём её в работу.\nВыберите категорию: 👇\n\n" + contactLine + "\n\nПишите текстом — стикеры и голосовые я не понимаю.",
                $session.companyName + " на связи.\nКакая проблема возникла?\nВыберите категорию 👇\n\n" + contactLine + "\n\nПишите текстом — стикеры и голосовые сообщения я не понимаю.",
                "Здравствуйте!\n" + $session.companyName + " готова помочь.\nОпишите проблему или сразу выберите категорию — так быстрее обработаем заявку. 👇\n\n" + contactLine + "\n\nПишите текстом — стикеры и голосовые сообщения я, к сожалению, не понимаю."
            ];
            $session.greeting = greetings[Math.floor(Math.random() * greetings.length)];
        a: {{$session.greeting}} || html = "Здравствуйте! Это ремонтная служба управляющей компании. Опишите проблему или выберите категорию.", htmlEnabled = false
        go!: /newNode_75
    @IntentGroup
        {
          "boundsTo" : "/newNode_4",
          "actions" : [ {
            "buttons" : [ {
              "name" : "{{$session.button_main[0]}}",
              "transition" : "/newNode_5"
            }, {
              "name" : "{{$session.button_main[1]}}",
              "transition" : "/newNode_13"
            }, {
              "name" : "{{$session.button_main[2]}}",
              "transition" : "/newNode_12"
            }, {
              "name" : "{{$session.button_main[3]}}",
              "transition" : "/newNode_70"
            } ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_75
        state: 1
            intent: /newNode_75/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_4
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_75",
                name: "newNode_75 buttons",
                handler: function($context) {
                  $reactions.buttons([
                    {text: "{{$session.button_main[0]}}"
                    , transition: "/newNode_5"
                    },
                    {text: "{{$session.button_main[1]}}"
                    , transition: "/newNode_13"
                    },
                    {text: "{{$session.button_main[2]}}"
                    , transition: "/newNode_12"
                    },
                    {text: "{{$session.button_main[3]}}"
                    , transition: "/newNode_70"
                    },
                  ]);
                }
            });

    state: newNode_5
        script:
            // = ЧИСТКА ТЕКСТА КНОПКИ =================
            var s = String($session.queryText || "").trim();
            // Значок = эмодзи-пара, BMP-символ (стрелки, знаки) и их "клеи" (варианты, склейки)
            var emojiHead = /^(?:[\uD83C-\uD83E][\uDC00-\uDFFF]|[\u2600-\u27BF\u2B00-\u2BFF\u2190-\u21FF]|\uFE0F|\u200D|\s)+/;
            var emojiTail = /(?:[\uD83C-\uD83E][\uDC00-\uDFFF]|[\u2600-\u27BF\u2B00-\u2BFF\u2190-\u21FF]|\uFE0F|\u200D|\s)+$/;
            // Срезаем значки с краёв
            s = s.replace(emojiHead, "").replace(emojiTail, "").trim();
            $session.name_priority = s;
            $session.priority = 0;
        script:
            // === ЗАПРОС ПРОБЛЕМЫ: СЛУЧАЙНЫЙ ВЫБОР ===
            // ============================================================
            var problemPrompts = [
                "Что именно произошло?\nВыберите категорию 👇",
                "Расскажите, что случилось?\nВыберите подходящую категорию 👇",
                "Опишите, пожалуйста, ситуацию.\nКакая категория вам подходит? 👇",
                "Что у вас произошло?\nВыберите категорию из списка 👇",
                "Итак, что случилось?\nВыбирайте категорию 👇"
            ];
            $session.problemPrompt = problemPrompts[Math.floor(Math.random() * problemPrompts.length)];
        a: {{$session.problemPrompt}}
        go!: /newNode_74
    @IntentGroup
        {
          "boundsTo" : "/newNode_5",
          "actions" : [ {
            "buttons" : [ {
              "name" : "{{$session.button_fist[0]}}",
              "transition" : "/newNode_8"
            }, {
              "name" : "{{$session.button_fist[1]}}",
              "transition" : "/newNode_8"
            }, {
              "name" : "{{$session.button_fist[2]}}",
              "transition" : "/newNode_8"
            }, {
              "name" : "{{$session.button_fist[3]}}",
              "transition" : "/newNode_8"
            }, {
              "name" : "{{$session.button_fist[4]}}",
              "transition" : "/newNode_8"
            } ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_74
        state: 1
            intent: /newNode_74/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_5
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_74",
                name: "newNode_74 buttons",
                handler: function($context) {
                  $reactions.buttons([
                    {text: "{{$session.button_fist[0]}}"
                    , transition: "/newNode_8"
                    },
                    {text: "{{$session.button_fist[1]}}"
                    , transition: "/newNode_8"
                    },
                    {text: "{{$session.button_fist[2]}}"
                    , transition: "/newNode_8"
                    },
                    {text: "{{$session.button_fist[3]}}"
                    , transition: "/newNode_8"
                    },
                    {text: "{{$session.button_fist[4]}}"
                    , transition: "/newNode_8"
                    },
                  ]);
                }
            });

    state: newNode_13
        script:
            // = ЧИСТКА ТЕКСТА КНОПКИ =================
            var s = String($session.queryText || "").trim();
            // Значок = эмодзи-пара, BMP-символ (стрелки, знаки) и их "клеи" (варианты, склейки)
            var emojiHead = /^(?:[\uD83C-\uD83E][\uDC00-\uDFFF]|[\u2600-\u27BF\u2B00-\u2BFF\u2190-\u21FF]|\uFE0F|\u200D|\s)+/;
            var emojiTail = /(?:[\uD83C-\uD83E][\uDC00-\uDFFF]|[\u2600-\u27BF\u2B00-\u2BFF\u2190-\u21FF]|\uFE0F|\u200D|\s)+$/;
            // Срезаем значки с краёв
            s = s.replace(emojiHead, "").replace(emojiTail, "").trim();
            $session.name_priority = s;
            $session.priority = 1;
        script:
            // === ВЫБОР ВИДА РАБОТ: СЛУЧАЙНЫЙ ВЫБОР ===
            // ============================================================
            var workPrompts = [
                "Укажите, какие мастера требуется 👇",
                "Какие мастера нужны? Выберите вариант 👇",
                "Что нужно сделать? Выберите подходящую бригаду мастеров 👇",
                "Уточните, пожалуйста, какие мастера требуется 👇",
                "Выберите, какие мастера вам нужны 👇"
            ];
            $session.workPrompt = workPrompts[Math.floor(Math.random() * workPrompts.length)];
        a: {{$session.workPrompt}}
        go!: /newNode_73
    @IntentGroup
        {
          "boundsTo" : "/newNode_13",
          "actions" : [ {
            "buttons" : [ {
              "name" : "{{$session.button_second[0]}}",
              "transition" : "/newNode_8"
            }, {
              "name" : "{{$session.button_second[1]}}",
              "transition" : "/newNode_8"
            }, {
              "name" : "{{$session.button_second[2]}}",
              "transition" : "/newNode_8"
            }, {
              "name" : "{{$session.button_second[3]}}",
              "transition" : "/newNode_8"
            } ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_73
        state: 1
            intent: /newNode_73/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_13
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_73",
                name: "newNode_73 buttons",
                handler: function($context) {
                  $reactions.buttons([
                    {text: "{{$session.button_second[0]}}"
                    , transition: "/newNode_8"
                    },
                    {text: "{{$session.button_second[1]}}"
                    , transition: "/newNode_8"
                    },
                    {text: "{{$session.button_second[2]}}"
                    , transition: "/newNode_8"
                    },
                    {text: "{{$session.button_second[3]}}"
                    , transition: "/newNode_8"
                    },
                  ]);
                }
            });

    state: newNode_12
        script:
            // = ЧИСТКА ТЕКСТА КНОПКИ =================
            var s = String($session.queryText || "").trim();
            // Значок = эмодзи-пара, BMP-символ (стрелки, знаки) и их "клеи" (варианты, склейки)
            var emojiHead = /^(?:[\uD83C-\uD83E][\uDC00-\uDFFF]|[\u2600-\u27BF\u2B00-\u2BFF\u2190-\u21FF]|\uFE0F|\u200D|\s)+/;
            var emojiTail = /(?:[\uD83C-\uD83E][\uDC00-\uDFFF]|[\u2600-\u27BF\u2B00-\u2BFF\u2190-\u21FF]|\uFE0F|\u200D|\s)+$/;
            // Срезаем значки с краёв
            s = s.replace(emojiHead, "").replace(emojiTail, "").trim();
            $session.name_priority = s;
            $session.priority = 2;
        script:
            // === ПРОСЬБА ПИСАТЬ ПОНЯТНО: СЛУЧАЙНЫЙ ВЫБОР ===
            // ============================================================
            var clarityPrompts = [
                "Напишите нам, что вас интересует — и мы решим ваш вопрос.\nЧтобы диспетчер всё понял, пожалуйста, используйте русский или латинский алфавит.",
                "Расскажите, что хотите — поможем разобраться.\nДля точного понимания используйте, пожалуйста, русский или латинский алфавит.",
                "Что вас интересует? Опишите кратко — мы всё решим.\nПишите, пожалуйста, буквами русского или латинского алфавита — так диспетчер быстрее поймёт суть.",
                "Поделитесь, что нужно — мы обязательно поможем.\nДля корректной обработки используйте русский или латинский алфавит.",
                "Опишите ваш запрос — мы найдём решение.\nПожалуйста, пишите буквами (русский или латинский алфавит), чтобы диспетчер точно понял задачу."
            ];
            $session.clarityPrompt = clarityPrompts[Math.floor(Math.random() * clarityPrompts.length)];
        a: {{$session.clarityPrompt}}
        go!: /newNode_72
    @IntentGroup
        {
          "boundsTo" : "/newNode_12",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_72
        state: 1
            intent: /newNode_72/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_18
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_72",
                name: "newNode_72 buttons",
                handler: function($context) {
                }
            });

    state: newNode_70
        script:
            // = ЧИСТКА ТЕКСТА КНОПКИ =================
            var s = String($session.queryText || "").trim();
            // Значок = эмодзи-пара, BMP-символ (стрелки, знаки) и их "клеи" (варианты, склейки)
            var emojiHead = /^(?:[\uD83C-\uD83E][\uDC00-\uDFFF]|[\u2600-\u27BF\u2B00-\u2BFF\u2190-\u21FF]|\uFE0F|\u200D|\s)+/;
            var emojiTail = /(?:[\uD83C-\uD83E][\uDC00-\uDFFF]|[\u2600-\u27BF\u2B00-\u2BFF\u2190-\u21FF]|\uFE0F|\u200D|\s)+$/;
            // Срезаем значки с краёв
            s = s.replace(emojiHead, "").replace(emojiTail, "").trim();
            $session.name_priority = s;
            $session.priority = 3;
        script:
            // === ПРОСЬБА УКАЗАТЬ ДОКУМЕНТЫ/НАЧИСЛЕНИЯ: СЛУЧАЙНЫЙ ВЫБОР ===
            // ============================================================
            var docsPrompts = [
                "Напишите, какие документы и начисления вас интересуют — мы предоставим всю необходимую информацию.\nЧтобы диспетчер всё понял, пожалуйста, используйте русский или латинский алфавит.",
                "Расскажите, какие документы или начисления хотите уточнить — всё найдём и расскажем.\nДля точного понимания используйте, пожалуйста, русский или латинский алфавит.",
                "Какие документы и начисления вас интересуют? Опишите кратко — мы подготовим нужную информацию.\nПишите, пожалуйста, буквами русского или латинского алфавита — так диспетчер быстрее разберётся.",
                "Поделитесь, какие документы или начисления нужно прояснить — мы всё предоставим.\nДля корректной обработки используйте русский или латинский алфавит.",
                "Опишите, какие документы и начисления вам нужны — мы соберём всю информацию.\nПожалуйста, пишите буквами (русский или латинский алфавит), чтобы диспетчер точно понял задачу."
            ];
            $session.docsPrompt = docsPrompts[Math.floor(Math.random() * docsPrompts.length)];
        a: {{$session.docsPrompt}}
        go!: /newNode_71
    @IntentGroup
        {
          "boundsTo" : "/newNode_70",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_71
        state: 1
            intent: /newNode_71/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_18
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_71",
                name: "newNode_71 buttons",
                handler: function($context) {
                }
            });

    state: newNode_8
        script:
            // = ЧИСТКА ТЕКСТА КНОПКИ =================
            var s = String($session.queryText || "").trim();
            // Значок = эмодзи-пара, BMP-символ (стрелки, знаки) и их "клеи" (варианты, склейки)
            var emojiHead = /^(?:[\uD83C-\uD83E][\uDC00-\uDFFF]|[\u2600-\u27BF\u2B00-\u2BFF\u2190-\u21FF]|\uFE0F|\u200D|\s)+/;
            var emojiTail = /(?:[\uD83C-\uD83E][\uDC00-\uDFFF]|[\u2600-\u27BF\u2B00-\u2BFF\u2190-\u21FF]|\uFE0F|\u200D|\s)+$/;
            // Срезаем значки с краёв
            s = s.replace(emojiHead, "").replace(emojiTail, "").trim();
            $session.post_priority = s;
        script:
            // === ПРОСЬБА ОПИСАТЬ КОРОЧЕ: СЛУЧАЙНЫЙ ВЫБОР ===
            // ============================================================
            var briefPrompts = [
                "Опишите, пожалуйста, короче суть проблемы в паре‑тройке предложений.\nЧтобы диспетчер всё понял, используйте русский или латинский алфавит.",
                "Напишите кратко — в 2–3 предложениях, что случилось.\nДля точного понимания используйте, пожалуйста, русский или латинский алфавит.",
                "Расскажите суть проблемы коротко — хватит 2–3 предложений.\nПишите буквами (русский или латинский алфавит), чтобы диспетчер быстрее разобрался.",
                "Пожалуйста, сформулируйте проблему в паре предложений — так обработаем быстрее.\nИспользуйте русский или латинский алфавит, чтобы всё было понятно.",
                "Коротко опишите ситуацию — 2–3 предложения вполне достаточно.\nЧтобы диспетчер точно понял задачу, пишите буквами русского или латинского алфавита."
            ];
            $session.briefPrompt = briefPrompts[Math.floor(Math.random() * briefPrompts.length)];
        a: {{$session.briefPrompt}}
        go!: /newNode_11
    @IntentGroup
        {
          "boundsTo" : "/newNode_8",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_11
        state: 1
            intent: /newNode_11/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_18
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_11",
                name: "newNode_11 buttons",
                handler: function($context) {
                }
            });

    state: newNode_18
        script:
            // = ПРОВЕРКА: ОПИСАНИЕ ЗАЯВКИ =================
            // ===== Нажатие кнопки из пройденного шага =====
            var btnInput = String($session.queryText || "").trim().toLowerCase();
            var isStaleBtn = false;
            for (var b = 0; b < $session.allButtons.length; b++) {
                if (btnInput === String($session.allButtons[b]).trim().toLowerCase()) { isStaleBtn = true; break; }
            }
            // Метка поля — для блока вывода
            $session.currentField = "problem";
            // ---- Флаги: сбрасываем ----
            $session.valid       = false;
            $session.profanity   = false;
            $session.tooLong     = false;
            $session.tooShort    = false;
            $session.bad_chars   = false;
            $session.emptyInput  = false;
            $session.invalidChars = false;
            $session.phoneOk        = false;
            $session.phoneErrorType = "";
            $session.staleButton = false;
            // Фиксируем нажатие кнопки из пройденного шага
            if (isStaleBtn) {
                $session.stale_count++;
                $session.staleButton = true;
            }
            if (!$session.staleButton) {
                // Режим смайлов для этого поля
                $session.emoji_mode = "quote";
                // ---- Вход и санитизация ----
                var s = String($session.queryText || "").trim();
                s = s.replace(/\u00A0/g, " ");  // неразрывный пробел → обычный
                // ===== Описание — не телефон / не набор цифр =====
                // Считаем ДО подстановки смайлов: режим «quote» добавляет буквы
                // («смайл»), и голый телефон сэмодзи проскочил бы как «текст»
                var digitCount = (s.match(/\d/g) || []).length;
                var extraLen = s.length - digitCount;
                var noLetters = !/[а-яёa-zA-Z]/.test(s);
                var isPhone = noLetters || (digitCount >= 10 && extraLen < 5);
                if (isPhone) {
                    $session.bad_chars = true;
                }
                // ===== Смайлы (только если это не телефон) =====
                var e;
                if (!isPhone) {
                    if ($session.emoji_mode === "quote") {
                        for (e = 0; e < $session.emoji_dict.length; e++) {
                            s = s.replace(new RegExp($session.emoji_dict[e][0], "g"), " «" + $session.emoji_dict[e][1] + "» ");
                        }
                        s = s.replace(/[\uD83C-\uD83E][\uDC00-\uDFFF]/g, " «смайл» ")
                             .replace(/[\u2600-\u27BF]/g, " «смайл» ");
                    } else {
                        for (e = 0; e < $session.emoji_dict.length; e++) {
                            s = s.replace(new RegExp($session.emoji_dict[e][0], "g"), " ");
                        }
                        s = s.replace(/[\uD83C-\uD83E][\uDC00-\uDFFF]/g, " ")
                             .replace(/[\u2600-\u27BF]/g, " ");
                    }
                    s = s.replace(/[\uFE0F\u200D]/g, "")
                         .trim();
                }
                // ---- Мат: готовим строку к проверке ----
                var low = s.toLowerCase().replace(/ё/g, "е");
                var profanity = false;
                var badChars = false;
                var i;
                if (s.length === 0) {
                    // Пустой ввод — переспросим без счётчика
                    $session.tooShort = true;
                    $session.emptyInput = true;
                } else if (!$session.bad_chars) {
                    // ===== Дубли подменных символов: @@ $$ =====
                    if (/[@$]{2,}/.test(s)) {
                        $session.bad_chars = true;
                    } else {
                        // Одиночные подмены — чиним
                        s = s.replace(/\$/g, "с");
                        s = s.replace(/@/g, "а");
                        low = s.toLowerCase().replace(/ё/g, "е");
                        // ===== Мат =====
                        for (i = 0; i < $session.badCyr.length; i++) {
                            if (low.indexOf($session.badCyr[i]) !== -1) { profanity = true; break; }
                        }
                        if (!profanity) {
                            for (i = 0; i < $session.badLat.length; i++) {
                                if (low.indexOf($session.badLat[i]) !== -1) { profanity = true; break; }
                            }
                        }
                        if (profanity) {
                            $session.profanity = true;
                        } else if (s.length < 5) {
                            // ===== Слишком коротко =====
                            $session.tooShort = true;
                        } else if (s.length > 300) {
                            // ===== Слишком длинно =====
                            $session.tooLong = true;
                        } else {
                            // ===== Белый список символов =====
                            badChars = /[^\s\u0400-\u04FFa-zA-Z0-9.,;:!?()\[\]«»'"№+\-—\/%]/.test(s);
                            if (badChars) {
                                $session.bad_chars = true;
                            } else {
                                // Успех: нормализация
                                s = s.replace(/\s+/g, " ");
                                s = s.charAt(0).toUpperCase() + s.slice(1).toLowerCase();
                                $session.problem = s;
                                $session.valid = true;
                            }
                        }
                    }
                }
            } // конец if (!$session.staleButton)
        script:
            // = БЛОК ВЫВОДА: СЧЁТЧИКИ ПОПЫТОК + УСЛОВИЕ (одинаковый после любого поля) =====
            // ---- Счётчики к числу (сессия хранит их строками) ----
            $session.violations      = Number($session.violations) || 0;
            $session.char_count      = Number($session.char_count) || 0;
            $session.short_count     = Number($session.short_count) || 0;
            $session.long_count      = Number($session.long_count) || 0;
            $session.nameAttempts    = Number($session.nameAttempts) || 0;
            $session.addressAttempts = Number($session.addressAttempts) || 0;
            $session.phoneAttempts   = Number($session.phoneAttempts) || 0;
            $session.stale_count     = Number($session.stale_count) || 0;
            // ---- Индекс последней фразы (прощания) ----
            var last = $session.attemptLimit - 1;
            $session.replyText = "";
            // ---- КНОПКА ИЗ ПРОЙДЕННОГО ШАГА: без поля, общий счётчик ----
            if ($session.staleButton) {
                var n = Math.min($session.stale_count, 3);
                $session.replyText = $session.stale_texts[n - 1];
                if ($session.stale_count >= $session.attemptLimit) {
                    $session.sessionOver = true;
                }
            // ---- УСПЕХ: реплика не нужна, идём по условию успеха ----
            } else if ($session.valid) {
                // ничего не делаем
            // ---- МАТ ----
            } else if ($session.profanity) {
                $session.violations = $session.violations + 1;
                if ($session.violations >= $session.attemptLimit) {
                    $session.sessionOver = true;
                    $session.replyText = $session.mat_texts[last];
                } else {
                    $session.replyText = $session.mat_texts[$session.violations - 1];
                }
            // ---- ПОСТОРОННИЕ СИМВОЛЫ / РАСКЛАДКА ----
            } else if ($session.bad_chars) {
                $session.char_count = $session.char_count + 1;
                if ($session.char_count >= $session.attemptLimit) {
                    $session.sessionOver = true;
                    $session.replyText = $session.char_texts[last];
                } else {
                    $session.replyText = $session.char_texts[$session.char_count - 1];
                }
            // ---- СЛИШКОМ КОРОТКО ----
            } else if ($session.tooShort) {
                if ($session.emptyInput) {
                    // пустоту не засчитываем — просто мягкий переспрос
                    $session.replyText = $session.short_texts[0];
                } else {
                    $session.short_count = $session.short_count + 1;
                    if ($session.short_count >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.short_texts[last];
                    } else {
                        $session.replyText = $session.short_texts[$session.short_count - 1];
                    }
                }
            // ---- СЛИШКОМ ДЛИННО: счётчик и массив зависят от поля ----
            } else if ($session.tooLong) {
                if ($session.currentField === "name") {
                    $session.nameAttempts = $session.nameAttempts + 1;
                    if ($session.nameAttempts >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.long_name_texts[last];
                    } else {
                        $session.replyText = $session.long_name_texts[$session.nameAttempts - 1];
                    }
                } else if ($session.currentField === "address") {
                    $session.addressAttempts = $session.addressAttempts + 1;
                    if ($session.addressAttempts >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.long_address_texts[last];
                    } else {
                        $session.replyText = $session.long_address_texts[$session.addressAttempts - 1];
                    }
                } else {
                    // описание заявки
                    $session.long_count = $session.long_count + 1;
                    if ($session.long_count >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.long_texts[last];
                    } else {
                        $session.replyText = $session.long_texts[$session.long_count - 1];
                    }
                }
            // ---- ОПЕЧАТКА «К.АСНАЯ» В АДРЕСЕ: переспрос без счётчика ----
            } else if ($session.invalidChars) {
                $session.replyText = $session.invalidchars_texts[0];
            // ---- ТЕЛЕФОН ----
            } else if ($session.currentField === "phone" && $session.phoneErrorType) {
                $session.phoneAttempts = $session.phoneAttempts + 1;
                if ($session.phoneAttempts >= $session.attemptLimit) {
                    // Третья ошибка любого типа — общее прощание
                    $session.sessionOver = true;
                    $session.replyText = $session.phoneBye;
                } else {
                    // Массив фраз по типу ошибки
                    var texts;
                    if ($session.phoneErrorType === "symbols") {
                        texts = $session.phone_symbols_texts;
                    } else if ($session.phoneErrorType === "short") {
                        texts = $session.phone_short_texts;
                    } else if ($session.phoneErrorType === "long") {
                        texts = $session.phone_long_texts;
                    } else {
                        texts = $session.phone_format_texts;
                    }
                    // Подставляем число цифр городского номера вместо %D%
                    $session.replyText = texts[$session.phoneAttempts - 1].replace(/%D%/g, $session.localDigits);
                }
            }
        if: $session.sessionOver === true
            go!: /newNode_15
        elseif: $session.valid === true
            go!: /newNode_31
        else:
            go!: /newNode_19

    state: newNode_19
        a: {{$session.replyText}}
        go!: /newNode_14
    @IntentGroup
        {
          "boundsTo" : "/newNode_19",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_14
        state: 1
            intent: /newNode_14/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_18
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_14",
                name: "newNode_14 buttons",
                handler: function($context) {
                }
            });

    state: newNode_15
        a: {{$session.replyText}}
        go!: /newNode_85
    @IntentGroup
        {
          "boundsTo" : "/newNode_15",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_85
        state: 1
            intent: /newNode_85/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_77
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_85",
                name: "newNode_85 buttons",
                handler: function($context) {
                }
            });

    state: newNode_31
        script:
            // = ОБНУЛЯЕМ СЧЁТЧИКИ ПЕРЕД НОВЫМ ВВОДОМ =====
            $session.violations    = 0;   // мат
            $session.char_count    = 0;   // посторонние символы / раскладка
            $session.short_count   = 0;   // слишком короткие ответы
            $session.long_count    = 0;   // слишком длинное описание заявки
            $session.nameAttempts  = 0;   // слишком длинная фамилия
            $session.stale_count   = 0;   // нажатия кнопок из пройденного шага
            // ---- Флаги текущего поля ----
            $session.valid       = false;
            $session.profanity   = false;
            $session.tooLong     = false;
            $session.tooShort    = false;
            $session.bad_chars   = false;
            $session.staleButton = false;
            $session.replyText   = "";
            // ---- Состояние сессии ----
            $session.sessionOver = false;
        a:  Пожалуйста введите
            вашу фамилию.
        go!: /newNode_30
    @IntentGroup
        {
          "boundsTo" : "/newNode_31",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_30
        state: 1
            intent: /newNode_30/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_32
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_30",
                name: "newNode_30 buttons",
                handler: function($context) {
                }
            });

    state: newNode_32
        script:
            // = ПРОВЕРКА: ФАМИЛИЯ =================
            // ===== Нажатие кнопки из пройденного шага =====
            var btnInput = String($session.queryText || "").trim().toLowerCase();
            var isStaleBtn = false;
            for (var b = 0; b < $session.allButtons.length; b++) {
                if (btnInput === String($session.allButtons[b]).trim().toLowerCase()) { isStaleBtn = true; break; }
            }
            // Метка поля — для блока вывода
            $session.currentField = "name";
            // ---- ПОЛНЫЙ сброс флагов ----
            $session.valid          = false;
            $session.profanity      = false;
            $session.tooLong        = false;
            $session.tooShort       = false;
            $session.bad_chars      = false;
            $session.invalidChars   = false;
            $session.emptyInput     = false;
            $session.phoneOk        = false;
            $session.phoneErrorType = "";
            $session.phoneMessage   = "";
            $session.staleButton    = false;
            // Фиксируем нажатие кнопки из пройденного шага
            if (isStaleBtn) {
                $session.stale_count++;
                $session.staleButton = true;
            }
            if (!$session.staleButton) {
                // Режим смайлов для этого поля
                $session.emoji_mode = "strip";
                // ---- Вход и санитизация ----
                var s = String($session.queryText || "").trim();
                s = s.replace(/\u00A0/g, " ");
                // ===== Смайлы вырезаем =====
                var e;
                for (e = 0; e < $session.emoji_dict.length; e++) {
                    s = s.replace(new RegExp($session.emoji_dict[e][0], "g"), " ");
                }
                s = s.replace(/[\uD83C-\uD83E][\uDC00-\uDFFF]/g, " ")
                     .replace(/[\u2600-\u27BF]/g, " ")
                     .replace(/[\uFE0F\u200D]/g, "")
                     .trim();
                var profanity = false;
                var badChars = false;
                var i;
                // ===== Дубли подменных символов: @@ $$ =====
                if (/[@$]{2,}/.test(s)) {
                    $session.bad_chars = true;
                } else {
                    // Одиночные подмены — чиним
                    s = s.replace(/\$/g, "с");
                    s = s.replace(/@/g, "а");
                    // ===== Мат =====
                    var low = s.toLowerCase().replace(/ё/g, "е");
                    for (i = 0; i < $session.badCyr.length; i++) {
                        if (low.indexOf($session.badCyr[i]) !== -1) { profanity = true; break; }
                    }
                    if (!profanity) {
                        for (i = 0; i < $session.badLat.length; i++) {
                            if (low.indexOf($session.badLat[i]) !== -1) { profanity = true; break; }
                        }
                    }
                    if (profanity) {
                        $session.profanity = true;
                    } else if (s.length > 40) {
                        // ===== Слишком длинная фамилия =====
                        $session.tooLong = true;
                    } else {
                        // ===== Белый список: только кириллица, пробел, дефис, апостроф =====
                        badChars = /[^А-ЯЁа-яё \-']/.test(s);
                        if (badChars) {
                            $session.bad_chars = true;
                        } else {
                            // ===== Успех: единый стиль «Семенов-Тань-Шанский» =====
                            s = s.toLowerCase();                    // сначала всё строчное
                            s = s.replace(/\s*-\s*/g, "-");         // дефис без пробелов
                            s = s.replace(/\s+/g, " ");             // один пробел
                            s = s.replace(/(^|[\s'\-])([а-яё])/g, function(_, sep, ch) {
                                return sep + ch.toUpperCase();      // заглавная после начала,
                            });                                     // пробела, апострофа и дефиса
                            $session.name = s;
                            $session.valid = true;
                        }
                    }
                }
            } // конец if (!$session.staleButton)
        script:
            // = БЛОК ВЫВОДА: СЧЁТЧИКИ ПОПЫТОК + УСЛОВИЕ (одинаковый после любого поля) =====
            // ---- Счётчики к числу (сессия хранит их строками) ----
            $session.violations      = Number($session.violations) || 0;
            $session.char_count      = Number($session.char_count) || 0;
            $session.short_count     = Number($session.short_count) || 0;
            $session.long_count      = Number($session.long_count) || 0;
            $session.nameAttempts    = Number($session.nameAttempts) || 0;
            $session.addressAttempts = Number($session.addressAttempts) || 0;
            $session.phoneAttempts   = Number($session.phoneAttempts) || 0;
            $session.stale_count     = Number($session.stale_count) || 0;
            // ---- Индекс последней фразы (прощания) ----
            var last = $session.attemptLimit - 1;
            $session.replyText = "";
            // ---- КНОПКА ИЗ ПРОЙДЕННОГО ШАГА: без поля, общий счётчик ----
            if ($session.staleButton) {
                var n = Math.min($session.stale_count, 3);
                $session.replyText = $session.stale_texts[n - 1];
                if ($session.stale_count >= $session.attemptLimit) {
                    $session.sessionOver = true;
                }
            // ---- УСПЕХ: реплика не нужна, идём по условию успеха ----
            } else if ($session.valid) {
                // ничего не делаем
            // ---- МАТ ----
            } else if ($session.profanity) {
                $session.violations = $session.violations + 1;
                if ($session.violations >= $session.attemptLimit) {
                    $session.sessionOver = true;
                    $session.replyText = $session.mat_texts[last];
                } else {
                    $session.replyText = $session.mat_texts[$session.violations - 1];
                }
            // ---- ПОСТОРОННИЕ СИМВОЛЫ / РАСКЛАДКА ----
            } else if ($session.bad_chars) {
                $session.char_count = $session.char_count + 1;
                if ($session.char_count >= $session.attemptLimit) {
                    $session.sessionOver = true;
                    $session.replyText = $session.char_texts[last];
                } else {
                    $session.replyText = $session.char_texts[$session.char_count - 1];
                }
            // ---- СЛИШКОМ КОРОТКО ----
            } else if ($session.tooShort) {
                if ($session.emptyInput) {
                    // пустоту не засчитываем — просто мягкий переспрос
                    $session.replyText = $session.short_texts[0];
                } else {
                    $session.short_count = $session.short_count + 1;
                    if ($session.short_count >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.short_texts[last];
                    } else {
                        $session.replyText = $session.short_texts[$session.short_count - 1];
                    }
                }
            // ---- СЛИШКОМ ДЛИННО: счётчик и массив зависят от поля ----
            } else if ($session.tooLong) {
                if ($session.currentField === "name") {
                    $session.nameAttempts = $session.nameAttempts + 1;
                    if ($session.nameAttempts >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.long_name_texts[last];
                    } else {
                        $session.replyText = $session.long_name_texts[$session.nameAttempts - 1];
                    }
                } else if ($session.currentField === "address") {
                    $session.addressAttempts = $session.addressAttempts + 1;
                    if ($session.addressAttempts >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.long_address_texts[last];
                    } else {
                        $session.replyText = $session.long_address_texts[$session.addressAttempts - 1];
                    }
                } else {
                    // описание заявки
                    $session.long_count = $session.long_count + 1;
                    if ($session.long_count >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.long_texts[last];
                    } else {
                        $session.replyText = $session.long_texts[$session.long_count - 1];
                    }
                }
            // ---- ОПЕЧАТКА «К.АСНАЯ» В АДРЕСЕ: переспрос без счётчика ----
            } else if ($session.invalidChars) {
                $session.replyText = $session.invalidchars_texts[0];
            // ---- ТЕЛЕФОН ----
            } else if ($session.currentField === "phone" && $session.phoneErrorType) {
                $session.phoneAttempts = $session.phoneAttempts + 1;
                if ($session.phoneAttempts >= $session.attemptLimit) {
                    // Третья ошибка любого типа — общее прощание
                    $session.sessionOver = true;
                    $session.replyText = $session.phoneBye;
                } else {
                    // Массив фраз по типу ошибки
                    var texts;
                    if ($session.phoneErrorType === "symbols") {
                        texts = $session.phone_symbols_texts;
                    } else if ($session.phoneErrorType === "short") {
                        texts = $session.phone_short_texts;
                    } else if ($session.phoneErrorType === "long") {
                        texts = $session.phone_long_texts;
                    } else {
                        texts = $session.phone_format_texts;
                    }
                    // Подставляем число цифр городского номера вместо %D%
                    $session.replyText = texts[$session.phoneAttempts - 1].replace(/%D%/g, $session.localDigits);
                }
            }
        if: $session.sessionOver === true
            go!: /newNode_40
        elseif: $session.valid === true
            go!: /newNode_43
        else:
            go!: /newNode_39

    state: newNode_39
        a: {{$session.replyText}}
        go!: /newNode_42
    @IntentGroup
        {
          "boundsTo" : "/newNode_39",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_42
        state: 1
            intent: /newNode_42/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_32
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_42",
                name: "newNode_42 buttons",
                handler: function($context) {
                }
            });

    state: newNode_40
        a: {{$session.replyText}}
        go!: /newNode_87
    @IntentGroup
        {
          "boundsTo" : "/newNode_40",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_87
        state: 1
            intent: /newNode_87/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_77
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_87",
                name: "newNode_87 buttons",
                handler: function($context) {
                }
            });

    state: newNode_43
        script:
            // = ОБНУЛЯЕМ СЧЁТЧИКИ ПЕРЕД НОВЫМ ВВОДОМ =====
            $session.violations    = 0;   // мат
            $session.char_count    = 0;   // посторонние символы / раскладка
            $session.short_count   = 0;   // слишком короткие ответы
            $session.long_count    = 0;   // слишком длинное описание заявки
            $session.nameAttempts  = 0;   // слишком длинная фамилия
            $session.stale_count   = 0;   // нажатия кнопок из пройденного шага
            // ---- Флаги текущего поля ----
            $session.valid       = false;
            $session.profanity   = false;
            $session.tooLong     = false;
            $session.tooShort    = false;
            $session.bad_chars   = false;
            $session.staleButton = false;
            $session.replyText   = "";
            // ---- Состояние сессии ----
            $session.sessionOver = false;
        a: Пожалуйста введите ваш адрес.
        go!: /newNode_44
    @IntentGroup
        {
          "boundsTo" : "/newNode_43",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_44
        state: 1
            intent: /newNode_44/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_45
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_44",
                name: "newNode_44 buttons",
                handler: function($context) {
                }
            });

    state: newNode_45
        script:
            // = ПРОВЕРКА И НОРМАЛИЗАЦИЯ АДРЕСА =================
            // ===== Нажатие кнопки из пройденного шага =====
            var btnInput = String($session.queryText || "").trim().toLowerCase();
            var isStaleBtn = false;
            for (var b = 0; b < $session.allButtons.length; b++) {
                if (btnInput === String($session.allButtons[b]).trim().toLowerCase()) { isStaleBtn = true; break; }
            }
            // Метка поля — для блока вывода
            $session.currentField = "address";
            // ---- ПОЛНЫЙ сброс флагов ----
            $session.valid          = false;
            $session.profanity      = false;
            $session.tooLong        = false;
            $session.tooShort       = false;
            $session.bad_chars      = false;
            $session.invalidChars   = false;
            $session.emptyInput     = false;
            $session.phoneOk        = false;
            $session.phoneErrorType = "";
            $session.phoneMessage   = "";
            $session.staleButton    = false;
            // Фиксируем нажатие кнопки из пройденного шага
            if (isStaleBtn) {
                $session.stale_count++;
                $session.staleButton = true;
            }
            if (!$session.staleButton) {
                // Режим смайлов для этого поля
                $session.emoji_mode = "strip";
                // ---- Вход и санитизация ----
                var s = String($session.queryText || "").trim();
                s = s.replace(/\u00A0/g, " ");  // неразрывный пробел → обычный
                // ===== Смайлы: вырезаем =====
                var e;
                for (e = 0; e < $session.emoji_dict.length; e++) {
                    s = s.replace(new RegExp($session.emoji_dict[e][0], "g"), " ");
                }
                s = s.replace(/[\uD83C-\uD83E][\uDC00-\uDFFF]/g, " ")
                     .replace(/[\u2600-\u27BF]/g, " ")
                     .replace(/[\uFE0F\u200D]/g, "")
                     .trim();
                var profanity = false;
                var badChars = false;
                var i;
                if (s.length === 0) {
                    // Пусто после вырезания смайлов — переспрос без счётчика
                    $session.tooShort = true;
                    $session.emptyInput = true;
                } else {
                    // ===== Дубли подменных символов: @@ $$ =====
                    if (/[@$]{2,}/.test(s)) {
                        $session.bad_chars = true;
                    } else {
                        // Одиночные подмены — чиним
                        s = s.replace(/\$/g, "с");
                        s = s.replace(/@/g, "а");
                        // ===== Мусорные символы в начале и конце =====
                        s = s.replace(/^[-\s.,;]+/, "").replace(/[\s.,;-]+$/, "").trim();
                        // ===== Случайный символ между цифрами =====
                        // «3. 50», «3*50», «3; 50» → «3 50». Слэш защищён: «5/3» — это корпус
                        s = s.replace(/(\d)\s*[^\d\s/а-яёa-zA-Z]\s*(\d)/g, "$1 $2");
                        if (s.length === 0) {
                            // Строка состояла только из мусора
                            $session.tooShort = true;
                            $session.emptyInput = true;
                        } else {
                            // ===== Адрес — не телефон =====
                            // Индекс в начале (5-6 цифр, дальше буквы) — допустим
                            var hasIndex = /^\d{5,6}(?=\s*[а-яёa-zA-Z])/i.test(s);
                            // Остаток строки без индекса — проверяем на длинные цифры в нём
                            var rest = hasIndex ? s.replace(/^\d{5,6}/, "") : s;
                            if (!/[а-яёa-zA-Z]/.test(s) || /\d{5,}/.test(rest)) {
                                $session.bad_chars = true;
                            }
                            // ===== Компактная форма «XкY» (до проверки длины) =====
                            // «5к8» в конце ввода → дом 5, кв. 8
                            // «5к8 36» → дом 5, корп. 8, кв. 36
                            // «5к8 ул Мира» → дом 5, корп. 8
                            s = s.replace(/(\d)\s*к\s*(\d+)(?=\s+\d)/gi, "$1 корп. $2 кв. ");
                            s = s.replace(/(\d)\s*к\s*(\d+)(?=\s+\S)/gi, "$1 корп. $2 ");
                            s = s.replace(/(\d)\s*к\s*(\d+)\s*$/i, "$1 кв. $2");
                            // ===== Мат: глобальные списки (кириллица + транслит) =====
                            var low = s.toLowerCase().replace(/ё/g, "е");
                            for (i = 0; i < $session.badCyr.length; i++) {
                                if (low.indexOf($session.badCyr[i]) !== -1) { profanity = true; break; }
                            }
                            if (!profanity) {
                                for (i = 0; i < $session.badLat.length; i++) {
                                    if (low.indexOf($session.badLat[i]) !== -1) { profanity = true; break; }
                                }
                            }
                            if (profanity) {
                                $session.profanity = true;
                            } else if (s.length < 5) {
                                // ===== Слишком коротко для адреса =====
                                $session.tooShort = true;
                            } else if (s.length > 150) {
                                // ===== Слишком длинно для адреса =====
                                $session.tooLong = true;
                            } else {
                                // ===== Белый список символов =====
                                badChars = /[^\sА-ЯЁа-яёa-zA-Z0-9.,/\-'№()]/.test(s);
                                if (badChars) {
                                    $session.bad_chars = true;
                                } else {
                                    // ============================================================
                                    // НОРМАЛИЗАЦИЯ
                                    // ============================================================
                                    // 0а. Дефисные названия: «саяно - шушинское» → «Саяно-Шушинское»
                                    s = s.replace(/([а-яё]{3,})\s*-\s*([а-яё]{3,})/gi, function(m, w1, w2) {
                                        return w1.charAt(0).toUpperCase() + w1.slice(1).toLowerCase() + "-" +
                                               w2.charAt(0).toUpperCase() + w2.slice(1).toLowerCase();
                                    });
                                    // 0в. Район: «район», «рн», «р-н» → «р-н.»
                                    s = s.replace(/(^|[\s,])(район|рн|р-н)\.?(?![а-яё])/gi, "$1р-н. ");
                                    // 0. Микрорайон: любые варианты → «мкр.»
                                    s = s.replace(/(^|[\s,])(микрорайон|микр-н|мкр-н|мкрн|мкр|мк)\.?(?![а-яё])/gi, "$1мкр. ");
                                    // 1. Пробел после точки при 2+ буквах: «ул.Мира» → «ул. Мира»
                                    s = s.replace(/([а-яё]{2,})\.([а-яё])/gi, "$1. $2");
                                    // 1а. Однобуквенное сокращение + ЗАГЛАВНАЯ после точки: «г.Арзамас» → «г. Арзамас»
                                    s = s.replace(/([гспдкш])\.([А-ЯЁ])/g, "$1. $2");
                                    // 1б. Сокращения без точки → с точкой (включая «нб» → «наб»)
                                    s = s.replace(/(^|[\s,])(пл|пр|ул|пер|бул|наб|нб|мкр|кв)\.?(?![а-яё])/gi, function(m, sep, w) {
                                        var base = w.toLowerCase();
                                        if (base === "нб") base = "наб";
                                        return sep + base + ". ";
                                    });
                                    // 1в. «г» без точки → «г.» (только перед словом с заглавной буквы)
                                    s = s.replace(/(^|[\s,])(г)\.?\s+(?=[А-ЯЁ])/gi, "$1г. ");
                                    // 2. Опечатка: строчная буква сразу после точки («к.асная», «п.ощадь»)
                                    if (/[а-яё]\.[а-яё]/.test(s)) {
                                        $session.valid = false;
                                        $session.invalidChars = true;
                                    } else {
                                        $session.valid = true;
                                        $session.profanity = false;
                                        $session.invalidChars = false;
                                        // 2.5. Компактная форма «XкY» (на случай, если не отработала выше)
                                        // «5к8» в конце ввода → кв. 8, «5к8 36» → корп. 8 кв. 36
                                        s = s.replace(/(\d)\s*к\s*(\d+)(?=\s+\d)/gi, "$1 корп. $2 кв. ");
                                        s = s.replace(/(\d)\s*к\s*(\d+)(?=\s+\S)/gi, "$1 корп. $2 ");
                                        s = s.replace(/(\d)\s*к\s*(\d+)\s*$/i, "$1 кв. $2");
                                        // 3. Цифра + кв/корп → пробел: «5/3кв» → «5/3 кв»
                                        s = s.replace(/(\d)(кв|корп)(?![а-яё])/gi, "$1 $2");
                                        // 3а. Буква + цифра → пробел: «Ленина15» → «Ленина 15»
                                        s = s.replace(/([а-яё])(?=\d)/gi, "$1 ");
                                        // 4. Полные слова → сокращения: «дом 7» → «д. 7»
                                        s = s.replace(/(^|[\s,])(дом|квартира|корпус)\.?\s*(?=\d)/gi, function(m, sep, w) {
                                            var map = { "дом": "д", "квартира": "кв", "корпус": "корп" };
                                            return sep + map[w.toLowerCase()] + ". ";
                                        });
                                        // 5. Сокращения перед цифрами: «д7», «д 7», «д.7» → «д. 7»
                                        var abbrList = [
                                            "пр-кт", "проспект", "просп", "мкрн", "мкр", "пгт", "р-н", "корп",
                                            "бул", "наб", "нб", "пер", "ул", "стр", "дп", "пл", "кв", "д", "к", "г", "с", "п", "ш"
                                        ];
                                        var pattern = "(^|[\\s,])(" + abbrList.join("|") + ")\\.?\\s*(?=\\d)";
                                        var re = new RegExp(pattern, "gi");
                                        s = s.replace(re, function(m, sep, abbr) {
                                            var base = abbr.toLowerCase();
                                            if (base === "пр-кт" || base === "проспект" || base === "просп") base = "пр";
                                            if (base === "мкрн") base = "мкр";
                                            if (base === "нб") base = "наб";
                                            return sep + base + ". ";
                                        });
                                        // 7. Запятые убираем → пробел, нормализуем пробелы и слэши
                                        s = s.replace(/\s*,\s*/g, " ");
                                        s = s.replace(/\s*\/\s*/g, "/");
                                        s = s.replace(/\s+/g, " ");
                                        // 8. Заглавные буквы в названиях
                                        //    (идёт ДО шага 9, чтобы сокращения после него остались в нижнем регистре)
                                        s = s.replace(/(^|[\s,(-])([а-яё])/g, function(_, sep, ch) {
                                            return sep + ch.toUpperCase();
                                        });
                                        // 9. Сокращения обратно в нижний регистр: «Корп.» → «корп.»
                                        var shortAbbr = [
                                            "ул", "пер", "пр", "пл", "бул", "наб", "мкрн", "мкр", "р-н", "рн",
                                            "корп", "кв", "стр", "дп", "пгт", "д", "к", "г", "с", "п", "ш"
                                        ];
                                        var patShort = "(^|[\\s,(-])(" + shortAbbr.join("|") + ")\\.";
                                        var reShort = new RegExp(patShort, "gi");
                                        s = s.replace(reShort, function(m, sep, w) {
                                            return sep + w.toLowerCase() + ".";
                                        });
                                        // 9а. Если адрес начинается с дома/квартиры — переносим в конец
                                        // «Д. 5 ул. Заречная» → «ул. Заречная д. 5»
                                        s = s.replace(/^(д\.\s*\d+(?:[\s\/]\d+)?(?:\s*к(?:в)?\.\s*\d+)?(?:\s*корп\.\s*\d+)?)\s+(.+)$/i, function(m, house, rest) {
                                            return rest + " " + house;
                                        });
                                        // 9б. Финальная страховка: сокращения — только в нижнем регистре
                                        s = s.replace(reShort, function(m, sep, w) {
                                            return sep + w.toLowerCase() + ".";
                                        });
                                        // 10. Страховка для JSON
                                        s = s.replace(/"/g, "'");
                                        $session.address = s;
                                    }
                                }
                            }
                        }
                    }
                }
            } // конец if (!$session.staleButton)
        script:
            // = БЛОК ВЫВОДА: СЧЁТЧИКИ ПОПЫТОК + УСЛОВИЕ (одинаковый после любого поля) =====
            // ---- Счётчики к числу (сессия хранит их строками) ----
            $session.violations      = Number($session.violations) || 0;
            $session.char_count      = Number($session.char_count) || 0;
            $session.short_count     = Number($session.short_count) || 0;
            $session.long_count      = Number($session.long_count) || 0;
            $session.nameAttempts    = Number($session.nameAttempts) || 0;
            $session.addressAttempts = Number($session.addressAttempts) || 0;
            $session.phoneAttempts   = Number($session.phoneAttempts) || 0;
            $session.stale_count     = Number($session.stale_count) || 0;
            // ---- Индекс последней фразы (прощания) ----
            var last = $session.attemptLimit - 1;
            $session.replyText = "";
            // ---- КНОПКА ИЗ ПРОЙДЕННОГО ШАГА: без поля, общий счётчик ----
            if ($session.staleButton) {
                var n = Math.min($session.stale_count, 3);
                $session.replyText = $session.stale_texts[n - 1];
                if ($session.stale_count >= $session.attemptLimit) {
                    $session.sessionOver = true;
                }
            // ---- УСПЕХ: реплика не нужна, идём по условию успеха ----
            } else if ($session.valid) {
                // ничего не делаем
            // ---- МАТ ----
            } else if ($session.profanity) {
                $session.violations = $session.violations + 1;
                if ($session.violations >= $session.attemptLimit) {
                    $session.sessionOver = true;
                    $session.replyText = $session.mat_texts[last];
                } else {
                    $session.replyText = $session.mat_texts[$session.violations - 1];
                }
            // ---- ПОСТОРОННИЕ СИМВОЛЫ / РАСКЛАДКА ----
            } else if ($session.bad_chars) {
                $session.char_count = $session.char_count + 1;
                if ($session.char_count >= $session.attemptLimit) {
                    $session.sessionOver = true;
                    $session.replyText = $session.char_texts[last];
                } else {
                    $session.replyText = $session.char_texts[$session.char_count - 1];
                }
            // ---- СЛИШКОМ КОРОТКО ----
            } else if ($session.tooShort) {
                if ($session.emptyInput) {
                    // пустоту не засчитываем — просто мягкий переспрос
                    $session.replyText = $session.short_texts[0];
                } else {
                    $session.short_count = $session.short_count + 1;
                    if ($session.short_count >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.short_texts[last];
                    } else {
                        $session.replyText = $session.short_texts[$session.short_count - 1];
                    }
                }
            // ---- СЛИШКОМ ДЛИННО: счётчик и массив зависят от поля ----
            } else if ($session.tooLong) {
                if ($session.currentField === "name") {
                    $session.nameAttempts = $session.nameAttempts + 1;
                    if ($session.nameAttempts >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.long_name_texts[last];
                    } else {
                        $session.replyText = $session.long_name_texts[$session.nameAttempts - 1];
                    }
                } else if ($session.currentField === "address") {
                    $session.addressAttempts = $session.addressAttempts + 1;
                    if ($session.addressAttempts >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.long_address_texts[last];
                    } else {
                        $session.replyText = $session.long_address_texts[$session.addressAttempts - 1];
                    }
                } else {
                    // описание заявки
                    $session.long_count = $session.long_count + 1;
                    if ($session.long_count >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.long_texts[last];
                    } else {
                        $session.replyText = $session.long_texts[$session.long_count - 1];
                    }
                }
            // ---- ОПЕЧАТКА «К.АСНАЯ» В АДРЕСЕ: переспрос без счётчика ----
            } else if ($session.invalidChars) {
                $session.replyText = $session.invalidchars_texts[0];
            // ---- ТЕЛЕФОН ----
            } else if ($session.currentField === "phone" && $session.phoneErrorType) {
                $session.phoneAttempts = $session.phoneAttempts + 1;
                if ($session.phoneAttempts >= $session.attemptLimit) {
                    // Третья ошибка любого типа — общее прощание
                    $session.sessionOver = true;
                    $session.replyText = $session.phoneBye;
                } else {
                    // Массив фраз по типу ошибки
                    var texts;
                    if ($session.phoneErrorType === "symbols") {
                        texts = $session.phone_symbols_texts;
                    } else if ($session.phoneErrorType === "short") {
                        texts = $session.phone_short_texts;
                    } else if ($session.phoneErrorType === "long") {
                        texts = $session.phone_long_texts;
                    } else {
                        texts = $session.phone_format_texts;
                    }
                    // Подставляем число цифр городского номера вместо %D%
                    $session.replyText = texts[$session.phoneAttempts - 1].replace(/%D%/g, $session.localDigits);
                }
            }
        if: $session.sessionOver === true
            go!: /newNode_52
        elseif: $session.valid === true
            go!: /newNode_64
        else:
            go!: /newNode_50

    state: newNode_50
        a: {{$session.replyText}}
        go!: /newNode_51
    @IntentGroup
        {
          "boundsTo" : "/newNode_50",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_51
        state: 1
            intent: /newNode_51/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_45
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_51",
                name: "newNode_51 buttons",
                handler: function($context) {
                }
            });

    state: newNode_52
        a: {{$session.replyText}}
        go!: /newNode_88
    @IntentGroup
        {
          "boundsTo" : "/newNode_52",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_88
        state: 1
            intent: /newNode_88/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_77
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_88",
                name: "newNode_88 buttons",
                handler: function($context) {
                }
            });

    state: newNode_64
        script:
            // = ОБНУЛЯЕМ СЧЁТЧИКИ ПЕРЕД НОВЫМ ВВОДОМ =====
            $session.violations    = 0;   // мат
            $session.char_count    = 0;   // посторонние символы / раскладка
            $session.short_count   = 0;   // слишком короткие ответы
            $session.long_count    = 0;   // слишком длинное описание заявки
            $session.nameAttempts  = 0;   // слишком длинная фамилия
            $session.stale_count   = 0;   // нажатия кнопок из пройденного шага
            // ---- Флаги текущего поля ----
            $session.valid       = false;
            $session.profanity   = false;
            $session.tooLong     = false;
            $session.tooShort    = false;
            $session.bad_chars   = false;
            $session.staleButton = false;
            $session.replyText   = "";
            // ---- Состояние сессии ----
            $session.sessionOver = false;
        a: Введите номер вашего телефона
        go!: /newNode_63
    @IntentGroup
        {
          "boundsTo" : "/newNode_64",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_63
        state: 1
            intent: /newNode_63/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_62
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_63",
                name: "newNode_63 buttons",
                handler: function($context) {
                }
            });

    state: newNode_62
        script:
            // = ПРОВЕРКА: ТЕЛЕФОН =================
            // ===== Нажатие кнопки из пройденного шага =====
            var btnInput = String($session.queryText || "").trim().toLowerCase();
            var isStaleBtn = false;
            for (var b = 0; b < $session.allButtons.length; b++) {
                if (btnInput === String($session.allButtons[b]).trim().toLowerCase()) { isStaleBtn = true; break; }
            }
            // Метка поля — для блока вывода
            $session.currentField = "phone";
            // ---- ПОЛНЫЙ сброс флагов ----
            $session.valid          = false;
            $session.profanity      = false;
            $session.tooLong        = false;
            $session.tooShort       = false;
            $session.bad_chars      = false;
            $session.invalidChars   = false;
            $session.emptyInput     = false;
            $session.phoneErrorType = "";
            $session.staleButton    = false;
            // Фиксируем нажатие кнопки из пройденного шага
            if (isStaleBtn) {
                $session.stale_count++;
                $session.staleButton = true;
            }
            if (!$session.staleButton) {
                // ---- Вход ----
                var raw = String($session.queryText || "").trim();
                var errorType = "";
                // 1. Отрезаем добавочные: доб, ext, /, #, *
                raw = raw.split(/(?:доб|ext|\/|#|\*)/i)[0];
                // 2. Есть ли буквы и посторонние символы
                //    (пробелы, тире и скобки разрешены — «8 (909) 287-39-17» проходит)
                if (/[^\d\+\s\-\(\)]/i.test(raw)) {
                    errorType = "symbols";
                }
                // 3. Оставляем только цифры
                var clean = raw.replace(/[^\d]/g, "");
                var phone = "";
                // 4. Нормализация
                if (/^8\d{10}$/.test(clean)) {
                    // мобильный в формате 8...
                    phone = clean;
                } else if (/^7\d{10}$/.test(clean)) {
                    // мобильный в формате +7 или 7...
                    phone = "8" + clean.slice(1);
                } else if (/^\d{10}$/.test(clean)) {
                    // полный номер без кода доступа: 9092873917 -> 8XXXXXXXXXX
                    phone = "8" + clean;
                } else if (/^\d{5,9}$/.test(clean)) {
                    // городской: доклеиваем код города из конфига
                    // 35607 -> 83147 + 35607 = 8314735607
                    if ($session.cityCode) {
                        phone = $session.cityCode + clean;
                    } else {
                        phone = clean; // страховка: код не прочитался
                    }
                }
                // всё остальное (2-4 цифры, пусто, мусор) валидным телефоном не станет
                // 5. Итог: только флаги, без счётчиков и фраз
                if (/^8\d{10}$/.test(phone)) {
                    // ---- Успех ----
                    $session.phone = phone;
                    $session.valid = true;
                } else {
                    // ---- Ошибка: только тип, фразы соберёт блок 2 ----
                    $session.phone = "";
                    if (!errorType) {
                        if (clean.length < 5) {
                            errorType = "short";
                        } else if (clean.length > 11) {
                            errorType = "long";
                        } else {
                            errorType = "format";
                        }
                    }
                    $session.phoneErrorType = errorType;
                }
            } // конец if (!$session.staleButton)
        script:
            // = БЛОК ВЫВОДА: СЧЁТЧИКИ ПОПЫТОК + УСЛОВИЕ (одинаковый после любого поля) =====
            // ---- Счётчики к числу (сессия хранит их строками) ----
            $session.violations      = Number($session.violations) || 0;
            $session.char_count      = Number($session.char_count) || 0;
            $session.short_count     = Number($session.short_count) || 0;
            $session.long_count      = Number($session.long_count) || 0;
            $session.nameAttempts    = Number($session.nameAttempts) || 0;
            $session.addressAttempts = Number($session.addressAttempts) || 0;
            $session.phoneAttempts   = Number($session.phoneAttempts) || 0;
            $session.stale_count     = Number($session.stale_count) || 0;
            // ---- Индекс последней фразы (прощания) ----
            var last = $session.attemptLimit - 1;
            $session.replyText = "";
            // ---- КНОПКА ИЗ ПРОЙДЕННОГО ШАГА: без поля, общий счётчик ----
            if ($session.staleButton) {
                var n = Math.min($session.stale_count, 3);
                $session.replyText = $session.stale_texts[n - 1];
                if ($session.stale_count >= $session.attemptLimit) {
                    $session.sessionOver = true;
                }
            // ---- УСПЕХ: реплика не нужна, идём по условию успеха ----
            } else if ($session.valid) {
                // ничего не делаем
            // ---- МАТ ----
            } else if ($session.profanity) {
                $session.violations = $session.violations + 1;
                if ($session.violations >= $session.attemptLimit) {
                    $session.sessionOver = true;
                    $session.replyText = $session.mat_texts[last];
                } else {
                    $session.replyText = $session.mat_texts[$session.violations - 1];
                }
            // ---- ПОСТОРОННИЕ СИМВОЛЫ / РАСКЛАДКА ----
            } else if ($session.bad_chars) {
                $session.char_count = $session.char_count + 1;
                if ($session.char_count >= $session.attemptLimit) {
                    $session.sessionOver = true;
                    $session.replyText = $session.char_texts[last];
                } else {
                    $session.replyText = $session.char_texts[$session.char_count - 1];
                }
            // ---- СЛИШКОМ КОРОТКО ----
            } else if ($session.tooShort) {
                if ($session.emptyInput) {
                    // пустоту не засчитываем — просто мягкий переспрос
                    $session.replyText = $session.short_texts[0];
                } else {
                    $session.short_count = $session.short_count + 1;
                    if ($session.short_count >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.short_texts[last];
                    } else {
                        $session.replyText = $session.short_texts[$session.short_count - 1];
                    }
                }
            // ---- СЛИШКОМ ДЛИННО: счётчик и массив зависят от поля ----
            } else if ($session.tooLong) {
                if ($session.currentField === "name") {
                    $session.nameAttempts = $session.nameAttempts + 1;
                    if ($session.nameAttempts >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.long_name_texts[last];
                    } else {
                        $session.replyText = $session.long_name_texts[$session.nameAttempts - 1];
                    }
                } else if ($session.currentField === "address") {
                    $session.addressAttempts = $session.addressAttempts + 1;
                    if ($session.addressAttempts >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.long_address_texts[last];
                    } else {
                        $session.replyText = $session.long_address_texts[$session.addressAttempts - 1];
                    }
                } else {
                    // описание заявки
                    $session.long_count = $session.long_count + 1;
                    if ($session.long_count >= $session.attemptLimit) {
                        $session.sessionOver = true;
                        $session.replyText = $session.long_texts[last];
                    } else {
                        $session.replyText = $session.long_texts[$session.long_count - 1];
                    }
                }
            // ---- ОПЕЧАТКА «К.АСНАЯ» В АДРЕСЕ: переспрос без счётчика ----
            } else if ($session.invalidChars) {
                $session.replyText = $session.invalidchars_texts[0];
            // ---- ТЕЛЕФОН ----
            } else if ($session.currentField === "phone" && $session.phoneErrorType) {
                $session.phoneAttempts = $session.phoneAttempts + 1;
                if ($session.phoneAttempts >= $session.attemptLimit) {
                    // Третья ошибка любого типа — общее прощание
                    $session.sessionOver = true;
                    $session.replyText = $session.phoneBye;
                } else {
                    // Массив фраз по типу ошибки
                    var texts;
                    if ($session.phoneErrorType === "symbols") {
                        texts = $session.phone_symbols_texts;
                    } else if ($session.phoneErrorType === "short") {
                        texts = $session.phone_short_texts;
                    } else if ($session.phoneErrorType === "long") {
                        texts = $session.phone_long_texts;
                    } else {
                        texts = $session.phone_format_texts;
                    }
                    // Подставляем число цифр городского номера вместо %D%
                    $session.replyText = texts[$session.phoneAttempts - 1].replace(/%D%/g, $session.localDigits);
                }
            }
        if: $session.sessionOver === true
            go!: /newNode_38
        elseif: $session.valid === true
            go!: /newNode_65
        else:
            go!: /newNode_68

    state: newNode_68
        a: {{$session.replyText}}
        go!: /newNode_37
    @IntentGroup
        {
          "boundsTo" : "/newNode_68",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_37
        state: 1
            intent: /newNode_37/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_62
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_37",
                name: "newNode_37 buttons",
                handler: function($context) {
                }
            });

    state: newNode_38
        a: {{$session.replyText}}
        go!: /newNode_89
    @IntentGroup
        {
          "boundsTo" : "/newNode_38",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_89
        state: 1
            intent: /newNode_89/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_77
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_89",
                name: "newNode_89 buttons",
                handler: function($context) {
                }
            });

    state: newNode_65
        a:  Вы ввели:
            Фамилия: {{$session.name}}
            Адрес: {{$session.address}}
            Телефон: {{$session.phone}}
            Заявка: {{$session.problem}}
            Сформировать и отправить заявку?
        go!: /newNode_66
    @IntentGroup
        {
          "boundsTo" : "/newNode_65",
          "actions" : [ {
            "buttons" : [ {
              "name" : "{{$session.button_final[0]}}",
              "transition" : "/newNode_61"
            }, {
              "name" : "{{$session.button_final[1]}}",
              "transition" : "/newNode_59"
            }, {
              "name" : "{{$session.button_final[2]}}",
              "transition" : "/newNode_47"
            } ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_66
        state: 1
            intent: /newNode_66/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_65
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_66",
                name: "newNode_66 buttons",
                handler: function($context) {
                  $reactions.buttons([
                    {text: "{{$session.button_final[0]}}"
                    , transition: "/newNode_61"
                    },
                    {text: "{{$session.button_final[1]}}"
                    , transition: "/newNode_59"
                    },
                    {text: "{{$session.button_final[2]}}"
                    , transition: "/newNode_47"
                    },
                  ]);
                }
            });

    state: newNode_59
        a: Спасибо. До свидания.
        go!: /newNode_60
    @IntentGroup
        {
          "boundsTo" : "/newNode_59",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_60
        state: 1
            intent: /newNode_60/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_77
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_60",
                name: "newNode_60 buttons",
                handler: function($context) {
                }
            });

    state: newNode_47
        a: Вернуться в начало?
        go!: /newNode_48
    @IntentGroup
        {
          "boundsTo" : "/newNode_47",
          "actions" : [ {
            "buttons" : [ {
              "name" : "{{$session.button_proof[0]}}",
              "transition" : "/newNode_77"
            }, {
              "name" : "{{$session.button_proof[1]}}",
              "transition" : "/newNode_61"
            } ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_48
        state: 1
            intent: /newNode_48/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_47
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_48",
                name: "newNode_48 buttons",
                handler: function($context) {
                  $reactions.buttons([
                    {text: "{{$session.button_proof[0]}}"
                    , transition: "/newNode_77"
                    },
                    {text: "{{$session.button_proof[1]}}"
                    , transition: "/newNode_61"
                    },
                  ]);
                }
            });

    state: newNode_61
        script:
            // = НОМЕР ЗАЯВКИ + ДАТА И ВРЕМЯ =================
            // --- Единая точка времени: переводим в московское (UTC+3) ---
            var t = new Date(Date.now() + 3 * 60 * 60 * 1000);
            // --- Вспомогательная: двузначное число ---
            var pad = function(n) { return n < 10 ? '0' + n : '' + n; };
            // --- Номер заявки: две буквы (день года) + время до 0,1 с ---
            // 24 буквы: без З (похожа на 3), О (на 0), Й, Ч, Щ, Ь, Ы, Ъ — неудобно диктовать
            var letters = "АБВГДЕЖИКЛМНПРСТУФХЦШЭЮЯ";
            // Точка отсчёта — 1 января ТЕКУЩЕГО года (в московском времени)
            var epoch = new Date(t.getFullYear(), 0, 1);
            var v = Math.floor((t - epoch) / 86400000); // день года: 0–365
            // Делитель 24 — по длине массива, иначе на 26 января выпадет undefined
            var c1 = letters[Math.floor(v / 24)];
            var c2 = letters[v % 24];
            // Десятые доли секунды — страховка от двух заявок в одну секунду
            var tenth = Math.floor(t.getMilliseconds() / 100);
            $session.number = c1 + c2 + pad(t.getHours()) +
                      pad(t.getMinutes()) + pad(t.getSeconds()) + tenth;
            // Пример: РЭ143275 = 334-й день года, 14:32:07.5
            // --- Дата и время заявки (из того же момента t) ---
            $session.data = pad(t.getDate()) + "." + pad(t.getMonth() + 1) + "." + t.getFullYear();
            // Пример: 09.12.2026
            $session.time = pad(t.getHours()) + "-" + pad(t.getMinutes());
            // Пример: 00-48
            if($session.post_priority === "OFF") $session.post_priority ="/------------/";
        script:
            $reactions.timeout({interval: _.template('1 seconds', {variable: '$session'})($session), targetState: '/newNode_57'});
        go!: /newNode_54

    state: newNode_54
        Email:
            destination = director@example.com
            subject = Новая заявка:  {{$session.number}}
            text = Поступила заявка на обслуживание.
                 • Заявка: {{$session.name_priority}}
                 • Тип работ: {{$session.post_priority}}
                 • Проблема: {{$session.problem}}
                 • Фамилия заявителя: {{$session.name}}
                 • Адрес: {{$session.address}}
                 • Телефон заявителя: {{$session.phone}}
                 Прошу принять в работу.
            files = []
            html = Поступила заявка на обслуживание.<br>&nbsp;• Заявка: {{$session.name_priority}}<br>&nbsp;• Тип работ: {{$session.post_priority}}<br>&nbsp;• Проблема: {{$session.problem}}<br>&nbsp;• Фамилия заявителя: {{$session.name}}<br>&nbsp;• Адрес: {{$session.address}}<br>&nbsp;• Телефон заявителя: {{$session.phone}}<br>&nbsp;Прошу принять в работу.
            htmlEnabled = true
            okState = /newNode_58
            errorState = /newNode_57

    state: newNode_57
        HttpRequest:
            url = https://tools.aimylogic.com/api/googlesheet2json?sheet=Исполнители&id=1TMHJS1dBdTp_fFEfquPMxXyA1vK2RZIpJAaYjMordJ0
            method = GET
            body = 
            okState = /newNode_56
            timeout = 0
            headers = []
            vars = [{"name":"rows","value":"$session.httpResponse"}]

    state: newNode_56
        script:
            //Поиск и валидация номера телефона
            $session.alarmPhone = "";
            $session.executorNote = "";
            var fallbackAlarmPhone = "8XXXXXXXXXX";
            var st = String($session.priority).trim();
            if (!$session.rows || !$session.rows.length) {
                $session.alarmPhone = fallbackAlarmPhone;
                $session.executorNote = "справочник недоступен — дежурный исполнитель";
            } else {
                for (var i = 0; i < $session.rows.length; i++) {
                    var row = $session.rows[i];
                    var rowStatus  = String(row["Статус заявки"]).trim();
                    var rowProblem = String(row["Тип работ"]).trim();
                    if (rowStatus === st && rowProblem === $session.name_priority) {
                        var phone = String(row["Номер телефона для СМС"]).trim();
                        var digits = phone.replace(/\D/g, "");
                        if (digits.length === 10) digits = "7" + digits;
                        if (digits.length === 11 && digits[0] === "8") digits = "7" + digits.slice(1);
                        if (digits.length === 11) {
                            $session.alarmPhone = digits;
                        } else {
                            $session.alarmPhone = fallbackAlarmPhone;
                            $session.executorNote = "в справочнике испорчены контакты — дежурный исполнитель";
                        }
                        break;
                    }
                }
                if ($session.executorNote === "" && !$session.alarmPhone) {
                    $session.alarmPhone = fallbackAlarmPhone;
                    $session.executorNote = "нет записи в справочнике — дежурный исполнитель";
                }
            }
            $session.canAlarmSms = String($session.alarmPhone).length === 11;
            // --- текст СМС исполнителю ---
            $session.smsText = String($session.name_priority || "") + " " +
                       String($session.problem || "") + " " +
                       String($session.address || "") + " " +
                       String($session.phone || "");
            $session.smsLen = $session.smsText.length;
        go!: /newNode_67

    state: newNode_67
        Sms:
            text = {{$session.smsText}}
            destination = {{$session.alarmPhone}}
            okState = /newNode_69
            errorState = /newNode_86

    state: newNode_69
        script:
            $session.status_phone = true;
        # Transition /newNode_80
        go!: /newNode_55

    state: newNode_58
        script:
            $session.status_email = true;

    state: newNode_86
        script:
            $session.smsNocount= $session.smsNocount + 1;
        if: $session.smsNocount < $session.attemptLimit
            go!: /newNode_56
        else:
            go!: /newNode_55

    state: newNode_55
        script:
            // ====== ДАННЫЕ ДЛЯ СТРОКИ ТАБЛИЦЫ ======
            $session.rowNumber  = String($session.number || "");          // номер заявки (из блока генерации)
            $session.rowClaim   = String($session.name_priority || "");   // заявка
            $session.rowType    = String($session.post_priority || "");   // тип работ
            $session.rowProblem = String($session.problem || "");         // проблема
            $session.rowName    = String($session.name || "");            // фамилия
            $session.rowAddress = String($session.address || "");         // адрес
            $session.rowPhone   = String($session.phone || "");           // телефон
            // дата и время берём из ранее полученных $session.data и $session.time (уже в московском времени)
            // $session.time в формате "00-48" — меняем тире на двоеточие
            $session.rowDate = String($session.data || "") + " " + String($session.time || "").replace("-", ":");
            // ====== СТАТУС ЗАЯВКИ + СТАТУС ОТПРАВКИ (КУДА УШЛО) ======
            var base = String($session.status || "Принята");
            var parts = [];
            if ($session.alarmPhone) {
                parts.push(($session.status_phone ? "СМС отправлено на " : "СМС не отправлено на ") + $session.alarmPhone);
            }
            if ($session.alarmEmail) {
                parts.push(($session.status_email ? "Email отправлен на " : "Email не отправлен на ") + $session.alarmEmail);
            }
            $session.rowStatus = parts.length ? base + "; " + parts.join("; ") : base;
            // ====== JSON ДЛЯ ЗАПИСИ В ТАБЛИЦУ (HTTP-запрос) ======
            $session.rowJson = JSON.stringify({
                "number":  $session.rowNumber,
                "claim":   $session.rowClaim,
                "works":   $session.rowType,
                "problem": $session.rowProblem,
                "name":    $session.rowName,
                "address": $session.rowAddress,
                "phone":   $session.rowPhone,
                "date":    $session.rowDate,
                "status":  $session.rowStatus
            });
        go!: /newNode_76

    state: newNode_76
        GoogleSheets:
            operationType = writeDataToLine
            integrationId = YOUR_INTEGRATION_ID
            spreadsheetId = 1TMHJS1dBdTp_fFEfquPMxXyA1vK2RZIpJAaYjMordJ0
            sheetName = Заявки
            body = {"values":["{{$session.rowNumber}}","{{$session.rowClaim}}","{{$session.rowType}}","{{$session.rowProblem}}","{{$session.rowName}}","{{$session.rowAddress}}"," {{$session.rowPhone}}","{{$session.rowDate}}","{{$session.rowStatus}}"]}
            okState = /newNode_78
            errorState = /newNode_79

    state: newNode_79
        script:
            $session.status_email = false;
        if: $session.status_email === false && $session.status_phone === false && $session.status_tab === false
            go!: /newNode_81
        else:
            go!: /newNode_78

    state: newNode_78
        a:  Спасибо ваша заявка принята.
            Номер Вашей заявки:
            {{$session.number}}
            Дата и время отправки:
            {{$session.rowDate}}.
        go!: /newNode_82
    @IntentGroup
        {
          "boundsTo" : "/newNode_78",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_82
        state: 1
            intent: /newNode_82/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_77
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_82",
                name: "newNode_82 buttons",
                handler: function($context) {
                }
            });

    state: newNode_81
        a: {{$session.status}}
        go!: /newNode_83
    @IntentGroup
        {
          "boundsTo" : "/newNode_81",
          "actions" : [ {
            "buttons" : [ ],
            "type" : "buttons"
          } ],
          "global" : false
        }
    state: newNode_83
        state: 1
            intent: /newNode_83/1

            go!: /

        state: Fallback
            event: noMatch
            go!: /newNode_77
        init:
            $jsapi.bind({
                type: "postProcess",
                path: "/newNode_83",
                name: "newNode_83 buttons",
                handler: function($context) {
                }
            });