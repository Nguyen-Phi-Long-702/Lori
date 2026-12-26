from typing import NamedTuple


class VocabularyItem(NamedTuple):
    question: str
    explanation: str
    alternatives: tuple[str, str, str]
    choice_only: bool = False


FAMILY = {
    "mother": VocabularyItem(
        "The formal word for ‘mum’ is ___.", "Mum là cách gọi thân mật của mother (mẹ).",
        ("aunt", "sister", "daughter"),
    ),
    "father": VocabularyItem(
        "What is a more formal word for ‘dad’? ___", "Dad là cách gọi thân mật của father (bố).",
        ("brother", "uncle", "son"),
    ),
    "children": VocabularyItem(
        "The plural of child is ___.", "Dạng số nhiều bất quy tắc của child là children.",
        ("childs", "childes", "childrens"),
    ),
    "brother": VocabularyItem(
        "Leo and I have the same parents. He is my ___.",
        "Leo và tôi có cùng bố mẹ. Từ chỉ anh hoặc em trai là brother.",
        ("uncle", "father", "cousin"), True,
    ),
    "sister": VocabularyItem(
        "I have one sibling. She is my ___.",
        "She cho biết người anh chị em này là nữ, nên dùng sister (chị hoặc em gái).",
        ("daughter", "mother", "niece"),
    ),
    "son": VocabularyItem(
        "I am a boy. My parents introduce me as their ___.",
        "Bố mẹ dùng son để giới thiệu con trai của mình.",
        ("uncle", "nephew", "father"), True,
    ),
    "daughter": VocabularyItem(
        "My parents have one child. I am a girl, so I am their ___.",
        "Con gái trong quan hệ với bố mẹ là daughter.",
        ("niece", "sister", "aunt"),
    ),
    "sibling": VocabularyItem(
        "What word can mean either a brother or a sister? ___",
        "Sibling là từ chỉ anh, chị hoặc em mà không phân biệt giới tính.",
        ("parent", "cousin", "grandchild"),
    ),
    "grandmother": VocabularyItem(
        "My dad's mother is my ___.", "Mẹ của bố là bà nội. Tiếng Anh dùng grandmother cho cả bà nội và bà ngoại.",
        ("sister", "aunt", "granddaughter"),
    ),
    "grandfather": VocabularyItem(
        "My mother’s father is my ___.",
        "Bố của mẹ là ông ngoại. Tiếng Anh dùng grandfather cho cả ông nội và ông ngoại.",
        ("uncle", "brother", "grandson"),
    ),
    "grandparent": VocabularyItem(
        "A grandmother or grandfather is a ___.", "Ông hoặc bà, tức bố hoặc mẹ của bố mẹ mình, là grandparent.",
        ("sibling", "cousin", "grandchild"),
    ),
    "aunt": VocabularyItem(
        "My father's sister is my ___.",
        "Chị hoặc em gái của bố là cô hoặc bác gái. Trong tiếng Anh, gọi người này là aunt.",
        ("niece", "mother", "sister"),
    ),
    "uncle": VocabularyItem(
        "My mother has a brother. He is my ___.",
        "Anh hoặc em trai của mẹ là bác hoặc cậu. Từ tiếng Anh tương ứng là uncle.",
        ("nephew", "father", "son"),
    ),
    "cousin": VocabularyItem(
        "My aunt has a son. He is my ___.", "Con của cô, dì, chú, bác hoặc cậu là anh chị em họ (cousin).",
        ("uncle", "father", "nephew"),
    ),
    "nephew": VocabularyItem(
        "My sister's son is my ___.", "Con trai của anh, chị hoặc em mình là cháu trai (nephew).",
        ("uncle", "grandson", "brother"),
    ),
    "niece": VocabularyItem(
        "My brother has a daughter. She is my ___.", "Con gái của anh, chị hoặc em mình là cháu gái (niece).",
        ("aunt", "granddaughter", "sister"),
    ),
    "grandson": VocabularyItem(
        "My daughter's son is my ___.", "Con trai của con mình là cháu trai (grandson), khác với nephew.",
        ("nephew", "grandfather", "uncle"),
    ),
    "granddaughter": VocabularyItem(
        "My son has a daughter. She is my ___.", "Con gái của con mình là cháu gái (granddaughter), khác với niece.",
        ("niece", "aunt", "grandmother"),
    ),
    "grandchild": VocabularyItem(
        "A grandson or a granddaughter is a ___.", "Grandchild chỉ cháu nội hoặc cháu ngoại, không phân biệt trai gái.",
        ("cousin", "grandparent", "sibling"),
    ),
    "husband": VocabularyItem(
        "The man I am married to is my ___.", "Người đàn ông mà mình kết hôn cùng là chồng (husband).",
        ("uncle", "son", "brother"), True,
    ),
    "wife": VocabularyItem(
        "The woman I am married to is my ___.", "Người phụ nữ mà mình kết hôn cùng là vợ (wife).",
        ("niece", "daughter", "mother"),
    ),
    "twin": VocabularyItem(
        "My sister and I were born just five minutes apart. She is my ___.",
        "Hai người con sinh đôi chỉ cách nhau năm phút. Mỗi người trong cặp sinh đôi là một twin.",
        ("cousin", "aunt", "niece"),
    ),
    "triplet": VocabularyItem(
        "Three babies are born together to one mother. Each baby is a ___.",
        "Mỗi em bé trong một ca sinh ba được gọi là triplet.",
        ("twin", "parent", "grandparent"), True,
    ),
    "relative": VocabularyItem(
        "My cousin is a member of my family. He is a ___ of mine.",
        "Anh chị em họ là người có họ hàng với mình. Từ chỉ một người họ hàng là relative.",
        ("sibling", "grandchild", "parent"), True,
    ),
    "stepfather": VocabularyItem(
        "My mum married again. Her new husband is not my dad. He is my ___.",
        "Chồng mới của mẹ, không phải bố ruột của tôi, là bố dượng (stepfather).",
        ("father-in-law", "grandfather", "son-in-law"),
    ),
    "stepmother": VocabularyItem(
        "Dad married again. His new wife is not my mum. She is my ___.",
        "Vợ mới của bố, không phải mẹ ruột của tôi, là mẹ kế (stepmother).",
        ("grandmother", "mother-in-law", "daughter-in-law"),
    ),
    "father-in-law": VocabularyItem(
        "My wife's father is my ___.", "Bố vợ hoặc bố chồng được gọi là father-in-law.",
        ("stepfather", "son-in-law", "grandfather"),
    ),
    "mother-in-law": VocabularyItem(
        "My husband's mother is my ___.",
        "Mẹ của chồng hoặc mẹ của vợ là mother-in-law.",
        ("stepmother", "grandmother", "daughter-in-law"),
    ),
    "son-in-law": VocabularyItem(
        "My daughter is married. Her husband is my ___.", "Chồng của con gái mình là con rể (son-in-law).",
        ("grandson", "father-in-law", "stepfather"),
    ),
    "daughter-in-law": VocabularyItem(
        "My son is married to Anna. His wife is my ___.", "Vợ của con trai mình là con dâu (daughter-in-law).",
        ("granddaughter", "mother-in-law", "stepmother"),
    ),
    "brother-in-law": VocabularyItem(
        "My sister's husband is my ___.", "Chồng của chị hoặc em gái là anh rể hoặc em rể (brother-in-law).",
        ("nephew", "son-in-law", "stepfather"), True,
    ),
    "sister-in-law": VocabularyItem(
        "My brother is married. His wife is my ___.", "Vợ của anh hoặc em trai là chị dâu hoặc em dâu (sister-in-law).",
        ("niece", "daughter-in-law", "mother-in-law"), True,
    ),
    "parents": VocabularyItem(
        "My mother and father are my ___.", "Khi nói chung về hai người là bố và mẹ, dùng dạng số nhiều parents.",
        ("cousins", "children", "grandparents"),
    ),
    "baby": VocabularyItem(
        "My little sister was born yesterday. What do we call a child this young? ___",
        "Em bé mới chào đời được gọi là baby.",
        ("teenager", "parent", "grandmother"),
    ),
    "birthday": VocabularyItem(
        "My son was born on 5 May. We celebrate his ___ on that date every year.",
        "Ngày kỷ niệm ngày sinh của một người là birthday.",
        ("wedding", "holiday", "weekend"),
    ),
    "family": VocabularyItem(
        "My parents, my brother and I are a ___ of four.",
        "Bố, mẹ, anh hoặc em trai và tôi tạo thành một gia đình bốn người (a family of four).",
        ("cousin", "parent", "sibling"), True,
    ),
    "wedding": VocabularyItem(
        "My aunt is getting married today. We are at her ___ ceremony.",
        "Buổi lễ kết hôn được gọi là wedding.",
        ("birthday", "picnic", "lesson"),
    ),
    "teenager": VocabularyItem(
        "My older brother is fourteen. He is a ___.",
        "Người từ 13 đến 19 tuổi được gọi là teenager. Anh tôi 14 tuổi nên thuộc nhóm này.",
        ("baby", "toddler", "newborn"),
    ),
    "only child": VocabularyItem(
        "Which phrase means a person with no brothers or sisters? An ___.",
        "Người không có anh chị em ruột là con một (only child).",
        ("uncle", "aunt", "adult"), True,
    ),
    "older": VocabularyItem(
        "I am ten. My sister is twelve, so she is two years ___ than me.",
        "Mười hai tuổi lớn hơn mười tuổi. So sánh tuổi dùng older than.",
        ("younger", "taller", "shorter"),
    ),
    "name": VocabularyItem(
        "On the form, Nguyen goes in the box for my family ___.",
        "Family name là họ. Trong ví dụ này, Nguyen là họ của người viết.",
        ("age", "day", "place"), True,
    ),
    "home": VocabularyItem(
        "My family lives here. This house is our ___.",
        "Home là nơi gia đình mình sinh sống, tức mái ấm của mình.",
        ("street", "town", "city"),
    ),
}

REVIEWED_VOCABULARY = {"gia đình": FAMILY}
