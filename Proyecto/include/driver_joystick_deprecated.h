

typedef enum {
    KEY_RIGHT = 0,
    KEY_UP ,
    KEY_DOWN ,
    KEY_LEFT,
    KEY_NONE
} button_t ;

typedef void (* button_callback_t ) ( void ) ;


typedef struct {
    button_t key ;
    button_callback_t on_press ;
    button_callback_t on_release ;
} button_cfg_t ;

typedef struct {
    button_cfg_t * button ; 
} joystick_cfg_t ;


void joystick_init(joystick_cfg_t * cfg);

void joystick_update();
