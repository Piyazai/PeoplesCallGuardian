package com.example.callguard.engine

/**
 * 号段数据导入、回滚失败的机器可读原因。
 *
 * 引擎与数据层只给出错误码，界面层负责翻译成当前语言的文案，
 * 这样英文界面下不会出现写死的中文提示。
 */
enum class DataError {
    /** 文件太小，不是 phone.dat。 */
    FILE_TOO_SMALL,

    /** 版本号不是 4 位数字。 */
    BAD_VERSION,

    /** 索引区偏移超出文件范围。 */
    BAD_INDEX_OFFSET,

    /** 索引区长度不是 9 的整数倍。 */
    BAD_INDEX_LENGTH,

    /** 号段记录过少。 */
    TOO_FEW_RECORDS,

    /** 索引区未按号段升序排列。 */
    INDEX_NOT_SORTED,

    /** 号段不是 7 位数字。 */
    BAD_PREFIX,

    /** 记录偏移越界。 */
    BAD_RECORD_OFFSET,

    /** 记录内容不完整。 */
    BAD_RECORD,

    /** 文件结构非法。 */
    BAD_STRUCTURE,

    /** 区号数量过少。 */
    TOO_FEW_AREA_CODES,

    /** 打不开或读不了所选文件。 */
    OPEN_FAILED,

    /** 读取文件时出错，附带异常信息。 */
    READ_FAILED,

    /** 文件超过导入上限，附带上限（MB）。 */
    FILE_TOO_LARGE,

    /** 文件为空。 */
    FILE_EMPTY,

    /** 写入应用私有目录失败，附带异常信息。 */
    WRITE_FAILED,

    /** 没有可回滚的版本。 */
    NOTHING_TO_ROLLBACK,

    /** 当前已是内置数据。 */
    ALREADY_BUILT_IN
}
